@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
package dev.mtg.assistant.explorer

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.EngineBuild
import dev.mtg.assistant.discovery.*
import kotlinx.serialization.json.*
import kotlinx.serialization.Serializable
import java.net.InetSocketAddress
import java.net.BindException
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.Properties
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicBoolean

private fun applicationRevision(): String = Properties().run {
    requireNotNull(ExplorerServer::class.java.getResourceAsStream("/application-build.properties")) {
        "Missing application provenance; rebuild through dev/dev.ps1"
    }.use(::load)
    getProperty("revision")
}

/** One shared catalog, one discovery worker and one retained run. No browser-supplied commands or files. */
internal class ExplorerServer(
    private val catalog: Catalog, port: Int = 8787, private val assets: Path? = null,
    private val revision: String = applicationRevision(), private val timeoutSeconds: Long = 120,
    private val images: CardImages = CardImages(assets?.toAbsolutePath()?.parent?.parent?.resolve("generated/explorer/image-metadata")),
    private val discovery: (String, String) -> DiscoveryReport = { name, objective -> discover(catalog, name, objective = objective) },
    private val lab: (LabScenario, String) -> LabResult = ::executeLab
) : AutoCloseable {
    companion object {
        init {
            // Bound slow request bodies and responses as well as research execution.
            System.getProperties().putIfAbsent("sun.net.httpserver.maxReqTime", "10")
            System.getProperties().putIfAbsent("sun.net.httpserver.maxRspTime", "180")
        }
    }
    private val worker = Executors.newSingleThreadExecutor()
    private val requests = ThreadPoolExecutor(4, 4, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue(16))
    private val occupied = AtomicBoolean(false)
    private val interactions by lazy { InteractionInvestigator(catalog, revision) }
    private val progress = ResearchProgressService(catalog, revision,
        System.getenv("EXPLORER_ORACLE_SNAPSHOT")?.takeIf { it.isNotBlank() }?.let(Path::of))
    private sealed interface RetainedRun {
        data class Focused(val run: StoredRun) : RetainedRun
        data class Composed(val run: StoredComposition) : RetainedRun
    }
    @Volatile private var latest: RetainedRun? = null
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", port), 16)
    val port: Int get() = server.address.port

    init {
        server.executor = requests
        server.createContext("/") { exchange ->
            try { handle(exchange) }
            catch (e: Exception) {
                System.err.println("Explorer request failed: ${e.cause ?: e}")
                runCatching { exchange.json(500, ApiError("INTERNAL_ERROR", "The application could not complete this request. See the service terminal.")) }
            } finally { exchange.close() }
        }
    }
    fun start() = server.start()

    private inline fun <reified T> HttpExchange.json(status: Int, value: T) {
        responseHeaders.set("Content-Type", "application/json; charset=utf-8")
        responseHeaders.set("Cache-Control", "no-store")
        responseHeaders.set("X-Content-Type-Options", "nosniff")
        // Stream large exports without constructing another complete report string/tree.
        sendResponseHeaders(status, 0)
        responseBody.use { reportJson.encodeToStream(value, it) }
    }

    private fun handle(x: HttpExchange) {
        if (x.requestHeaders.getFirst("Host") !in setOf("127.0.0.1:$port", "localhost:$port")) {
            x.json(403, ApiError("HOST_REJECTED", "Use the loopback Explorer address.")); return
        }
        val origin = x.requestHeaders.getFirst("Origin")
        if (origin != null && origin !in setOf("http://127.0.0.1:$port", "http://localhost:$port")) {
            x.json(403, ApiError("ORIGIN_REJECTED", "Cross-origin requests are disabled.")); return
        }
        val path = x.requestURI.path
        when (path) {
            "/api/v1/progress/global-baseline", "/api/v1/progress/verification-baseline", "/api/v1/progress/verification-cost-baseline" -> if (x.requestMethod == "GET") {
                val source = javaClass.getResourceAsStream(when { path.endsWith("verification-cost-baseline")->"/verification-cost-baseline.json.gz";path.endsWith("verification-baseline")->"/verification-baseline.json.gz";else->"/global-commander-baseline.json.gz" })
                if(source == null) x.json(404,ApiError("BASELINE_UNAVAILABLE","No requested baseline is packaged; no trend can be inferred."))
                else java.util.zip.GZIPInputStream(source).bufferedReader(Charsets.UTF_8).use { x.json(200,reportJson.parseToJsonElement(it.readText())) }
                return
            }
            "/api/v1/health" -> if (x.requestMethod == "GET") {
                x.json(200, mapOf("status" to "ready", "argentumCommit" to EngineBuild.revision,
                    "engineMode" to EngineBuild.mode, "applicationRevision" to revision)); return
            }
            "/api/v1/objectives" -> if (x.requestMethod == "GET") { x.json(200, objectives); return }
            "/api/v1/keyword-capabilities" -> if (x.requestMethod == "GET") {
                x.json(200, objectiveKeywords.sortedBy { it.displayName }.associate { it.name to it.displayName })
                return
            }
            "/api/v1/progress/history" -> if (x.requestMethod == "GET") {
                val source = javaClass.getResource("/research-history.json")
                if (source == null) x.json(404, ApiError("BASELINE_UNAVAILABLE", "No retained comparable baseline is packaged."))
                else x.json(200, reportJson.parseToJsonElement(source.readText()))
                return
            }
            "/api/v1/progress", "/api/v1/progress/mechanics", "/api/v1/progress/external", "/api/v1/progress/global", "/api/v1/progress/commanders", "/api/v1/progress/objectives", "/api/v1/progress/pilot", "/api/v1/progress/verification", "/api/v1/progress/activation-costs", "/api/v1/progress/cost-examination", "/api/v1/progress/instructions", "/api/v1/progress/facts" -> if (x.requestMethod == "GET") {
                runResearch(x) { _, _ -> when (path) {
                    "/api/v1/progress/global" -> progress.globalRecords?.let { exportResponse(it) } ?: exportResponse(progress.report.global)
                    "/api/v1/progress/commanders" -> progress.commanders?.let { exportResponse(it) } ?: exportResponse(progress.report.global)
                    "/api/v1/progress/objectives" -> exportResponse(progress.objectiveInventory)
                    "/api/v1/progress/pilot" -> exportResponse(progress.pilot)
                    "/api/v1/progress/verification" -> exportResponse(progress.verification)
                    "/api/v1/progress/activation-costs" -> exportResponse(progress.activationCosts)
                    "/api/v1/progress/cost-examination" -> exportResponse(progress.costExamination)
                    "/api/v1/progress/instructions" -> exportResponse(progress.instructionRecords)
                    "/api/v1/progress/facts" -> exportResponse(progress.factRecords)
                    "/api/v1/progress/mechanics" -> exportResponse(progress.nativeCoverage)
                    "/api/v1/progress/external" -> progress.externalRecords?.let { exportResponse(it) }
                        ?: exportResponse(progress.report.external)
                    else -> exportResponse(progress.report)
                } }; return
            }
            "/api/v1/commander", "/api/v1/discover" -> { research(x, path.endsWith("discover")); return }
            "/api/v1/composition" -> { compose(x); return }
            "/api/v1/commander-view" -> { research(x, false, true); return }
            "/api/v1/lab/scenarios" -> if (x.requestMethod == "GET") {
                x.json(200, labListing()); return
            }
            "/api/v1/lab/execute" -> { executeScenario(x); return }
            "/api/v1/interactions/producer" -> {
                val request = x.readRequest<InteractionProducerRequest>("Supply an exact producing card name.") {
                    require(validInteractionText(it.producer, 200))
                } ?: return
                runResearch(x) { _, _ -> interactionResponse { exportResponse(interactions.producer(request.producer)) } }
                return
            }
            "/api/v1/interactions/search" -> {
                val request = x.readRequest<InteractionSearchRequest>("Supply a producer, its action ID, and bounded search conditions.") {
                    require(validInteractionText(it.producer, 200) && validInteractionText(it.actionId, 400))
                    require(it.name.length <= 120 && it.name.none(Char::isISOControl) && it.page in 0..500)
                } ?: return
                runResearch(x) { _, _ -> interactionResponse { exportResponse(interactions.search(request)) } }
                return
            }
        }
        if (path.startsWith("/api/v1/runs/")) { evidence(x, path); return }
        if (path.startsWith("/api/v1/compositions/")) { compositionEvidence(x, path); return }
        if (path.startsWith("/api/")) { x.json(404, ApiError("NOT_FOUND", "Unknown API route or method.")); return }
        staticFile(x, path)
    }

    private data class Response(val status: Int, val body: JsonElement? = null, val write: ((HttpExchange)->Unit)? = null)
    // Keep the original typed immutable report until streaming; a second complete JSON tree can exhaust 1 GB.
    private inline fun <reified T> exportResponse(value:T)=Response(200,write={ exchange->exchange.json(200,value) })
    private fun validInteractionText(value: String, max: Int) =
        value.isNotBlank() && value.length <= max && value.none(Char::isISOControl)

    private fun interactionResponse(work: () -> Response): Response = try { work() }
    catch (e: InteractionInputError) {
        Response(if (e.code == "PRODUCER_NOT_FOUND") 404 else 422,
            reportJson.encodeToJsonElement(ApiError(e.code, checkNotNull(e.message))))
    }
    @Serializable private data class LabRequest(val scenarioId: String)

    private fun executeScenario(x: HttpExchange) {
        val request = x.readRequest<LabRequest>("Supply only a curated scenario ID.") ?: return
        val scenario = LabScenarios.all[request.scenarioId]
        if (scenario == null) {
            x.json(404, ApiError("SCENARIO_NOT_FOUND", "Choose a scenario from the Lab.")); return
        }
        runResearch(x) { _, _ ->
            Response(200, reportJson.encodeToJsonElement(lab(scenario, revision)))
        }
    }

    private inline fun <reified T> HttpExchange.readRequest(message: String, showValidation: Boolean = false, validate: (T) -> Unit = {}): T? {
        if (requestMethod != "POST") { json(405, ApiError("METHOD_NOT_ALLOWED", "Use POST with JSON.")); return null }
        if (!requestHeaders.getFirst("Content-Type")?.substringBefore(';')?.trim().equals("application/json", true)) {
            json(415, ApiError("CONTENT_TYPE", "Use application/json.")); return null
        }
        val bytes = requestBody.readNBytes(4097)
        if (bytes.size > 4096) { json(413, ApiError("REQUEST_TOO_LARGE", "Request limit is 4096 bytes.")); return null }
        val value = try {
            reportJson.decodeFromString<T>(bytes.toString(Charsets.UTF_8))
        } catch (_: IllegalArgumentException) {
            json(400, ApiError("INVALID_REQUEST", message)); return null
        }
        return try { value.also(validate) }
        catch (e: IllegalArgumentException) {
            json(400, ApiError("INVALID_REQUEST", if (showValidation) e.message ?: message else message)); null
        }
    }

    private fun research(x: HttpExchange, discoveryRequested: Boolean, viewRequested: Boolean = false) {
        val request = x.readRequest<ResearchRequest>("Supply one exact commander name and, for discovery, an existing objective ID.") {
            require(it.commander.isNotBlank() && it.commander.length <= 200 && it.commander.none(Char::isISOControl))
            require(if (discoveryRequested || viewRequested) objectives.any { o -> o.id == it.objective } else it.objective == null)
        } ?: return
        runResearch(x, discoveryRequested) { started, startedNanos ->
            val inspected = inspectCommander(catalog, request.commander)
            if (!discoveryRequested) Response(200, if (viewRequested) {
                val image = catalog.card(request.commander)?.takeIf { inspected.selectable }?.let { images.resolve(listOf(0 to it)).single() }
                reportJson.encodeToJsonElement(commanderView(catalog, request.commander, inspected, request.objective!!, image))
            } else reportJson.encodeToJsonElement(inspected))
            else if (!inspected.selectable) Response(422, reportJson.encodeToJsonElement(ApiError(
                "COMMANDER_BLOCKED", "This commander cannot be selected in this catalog.", inspected)))
            else {
                val report = discovery(request.commander, request.objective!!)
                val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos)
                if (elapsed >= timeoutSeconds * 1000) Response(504, reportJson.encodeToJsonElement(timeoutError()))
                else {
                    val run = StoredRun(catalog, report, started, elapsed, revision)
                    val body = reportJson.encodeToJsonElement(run.summary)
                    if (System.nanoTime() - startedNanos >= TimeUnit.SECONDS.toNanos(timeoutSeconds))
                        Response(504, reportJson.encodeToJsonElement(timeoutError()))
                    else {
                        // Publish before releasing the gate: newer requests cannot be overwritten by older handlers.
                        latest = RetainedRun.Focused(run)
                        Response(200, body)
                    }
                }
            }
        }
    }

    private fun compose(x: HttpExchange) {
        val request = x.readRequest<CompositionRequest>("Supply a version 1 composition expression.", showValidation = true) {
            it.validate()
        } ?: return
        runResearch(x, invalidateDiscovery = true) { _, startedNanos -> compose(request, startedNanos) }
    }

    private fun compose(request: CompositionRequest, startedNanos: Long): Response {
        request.commander?.let { name ->
            val inspected = inspectCommander(catalog, name)
            if (!inspected.selectable) return Response(422, reportJson.encodeToJsonElement(ApiError(
                "COMMANDER_BLOCKED", "This commander cannot be selected in this catalog.", inspected)))
        }
        val discovery = ComposedDiscovery(catalog, request, revision)
        val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos)
        val run = StoredComposition(discovery, elapsed, catalog)
        val body = reportJson.encodeToJsonElement(run.summary)
        if (System.nanoTime() - startedNanos >= TimeUnit.SECONDS.toNanos(timeoutSeconds))
            return Response(504, reportJson.encodeToJsonElement(timeoutError()))
        latest = RetainedRun.Composed(run)
        return Response(200, body)
    }

    private fun compositionEvidence(x: HttpExchange, path: String) {
        val parts = path.removePrefix("/api/v1/compositions/").split('/')
        if (parts.size == 4 && parts[1] == "candidates" && parts[3] == "select") {
            selectCompositionCommander(x, parts[0], parts[2]); return
        }
        val run = (latest as? RetainedRun.Composed)?.run
        if (run == null || parts.firstOrNull() != run.id) {
            x.json(410, ApiError("RUN_EXPIRED", "Only the latest Discover run is retained.")); return
        }
        if (parts.getOrNull(1) == "candidates") {
            compositionCandidates(x, run, parts.drop(2)); return
        }
        if (parts.size == 2 && parts[1] == "page") {
            val request = x.readRequest<CompositionPageRequest>("Supply a result category and valid page offset.") { it.validate() } ?: return
            x.json(200, run.page(request)); return
        }
        if (x.requestMethod != "GET") { x.json(405, ApiError("METHOD_NOT_ALLOWED", "Use GET.")); return }
        if (parts.size == 2 && parts[1] == "report") {
            x.responseHeaders.set("Content-Disposition", "attachment; filename=composition-${run.id}.json")
            x.json(200, run.report); return
        }
        if (parts.size == 3 && parts[1] == "cards") {
            val index = parts[2].toIntOrNull()
            if (index != null && index in run.report.cards.indices) {
                runResearch(x) { _, _ ->
                    if ((latest as? RetainedRun.Composed)?.run !== run)
                        Response(410, reportJson.encodeToJsonElement(ApiError("RUN_EXPIRED", "Only the latest Discover run is retained.")))
                    else exportResponse(checkNotNull(run.card(index)))
                }
                return
            }
        }
        x.json(404, ApiError("NOT_FOUND", "No such card or evidence route in this run."))
    }

    private fun compositionCandidates(x: HttpExchange, run: StoredComposition, parts: List<String>) {
        if (run.report.summary.commander != null) {
            x.json(422, ApiError("COMMANDER_SCOPE", "Explore candidates from a completed run without a commander.")); return
        }
        if (parts.isEmpty()) {
            val request = x.readRequest<CommanderCandidateRequest>("Supply a valid candidate filter.") { it.validate() } ?: return
            runResearch(x) { _, _ ->
                if ((latest as? RetainedRun.Composed)?.run !== run) expiredComposition()
                else exportResponse(run.commanders.page(run.id, request))
            }
            return
        }
        val index = parts.first().toIntOrNull()
        if (index == null || parts.size != 2 || parts[1] != "image") {
            x.json(404, ApiError("NOT_FOUND", "No such candidate route.")); return
        }
        if (x.requestMethod != "GET") { x.json(405, ApiError("METHOD_NOT_ALLOWED", "Use GET.")); return }
        val candidate = run.commanders.candidate(index)
        if (candidate == null) x.json(404, ApiError("NOT_FOUND", "No such commander candidate."))
        else x.json(200, images.resolve(listOf(index to checkNotNull(catalog.card(candidate.card.card)))).single())
    }

    private fun selectCompositionCommander(x: HttpExchange, runId: String, value: String) {
        if (x.requestMethod != "POST") { x.json(405, ApiError("METHOD_NOT_ALLOWED", "Use POST.")); return }
        x.readRequest<JsonObject>("Supply an empty selection request.") { require(it.isEmpty()) } ?: return
        val index = value.toIntOrNull()
        if (index == null) { x.json(404, ApiError("NOT_FOUND", "No such commander candidate.")); return }
        runResearch(x) { _, startedNanos ->
            val request = selectionRequest(runId, index)
            if (request != null) {
                latest = null
                compose(request, startedNanos)
            } else if ((latest as? RetainedRun.Composed)?.run?.id != runId) expiredComposition()
            else Response(422, reportJson.encodeToJsonElement(
                ApiError("COMMANDER_BLOCKED", "Choose a selectable commander from the unscoped run.")))
        }
    }

    private fun selectionRequest(runId: String, index: Int): CompositionRequest? {
        val run = (latest as? RetainedRun.Composed)?.run?.takeIf { it.id == runId } ?: return null
        if (run.report.summary.commander != null) return null
        val candidate = run.commanders.candidate(index)?.takeIf { it.compatible != null } ?: return null
        return run.report.summary.request.copy(commander = candidate.card.card)
    }

    private fun expiredComposition() = Response(410, reportJson.encodeToJsonElement(
        ApiError("RUN_EXPIRED", "Only the latest Discover run is retained.")))

    private fun runResearch(x: HttpExchange, invalidateDiscovery: Boolean = false, work: (Instant, Long) -> Response) {
        if (!occupied.compareAndSet(false, true)) { x.json(409, ApiError("BUSY", "Research is still running. Wait before retrying.")); return }
        if (invalidateDiscovery) latest = null
        val started = Instant.now()
        val startedNanos = System.nanoTime()
        val future = worker.submit(Callable {
            try {
                val response = work(started, startedNanos)
                if (!invalidateDiscovery && System.nanoTime() - startedNanos >= TimeUnit.SECONDS.toNanos(timeoutSeconds))
                    Response(504, reportJson.encodeToJsonElement(timeoutError()))
                else response
            } finally { occupied.set(false) }
        })
        try {
            val response = future.get(timeoutSeconds, TimeUnit.SECONDS)
            response.write?.invoke(x) ?: x.json(response.status, requireNotNull(response.body))
        } catch (_: TimeoutException) {
            // Do not release the gate or queue another extraction while uninterruptible work finishes.
            // Late results are never published (deadline checked in the worker).
            x.json(504, timeoutError())
        }
    }
    private fun timeoutError() = ApiError("TIMEOUT",
        "Research exceeded ${timeoutSeconds}s. The worker stays reserved until it finishes; restart the service if it does not recover.")

    private fun evidence(x: HttpExchange, path: String) {
        if (x.requestMethod != "GET") { x.json(405, ApiError("METHOD_NOT_ALLOWED", "Use GET.")); return }
        val parts = path.removePrefix("/api/v1/runs/").split('/')
        val run = (latest as? RetainedRun.Focused)?.run
        if (run == null || parts.firstOrNull() != run.id) {
            x.json(410, ApiError("RUN_EXPIRED", "This run is no longer retained. Run discovery again; only the latest run is kept.")); return
        }
        if (parts.size == 2 && parts[1] == "coverage" && run.coverage != null) {
            x.json(200, run.coverage); return
        }
        if (parts.size == 2 && parts[1] == "report") {
            x.responseHeaders.set("Content-Disposition", "attachment; filename=explorer-${run.id}.json")
            x.json(200, run.export); return
        }
        if (parts.size == 2 && parts[1] == "images") {
            val query = x.requestURI.rawQuery.orEmpty()
            val indices = query.removePrefix("indices=").split(',').map { it.toIntOrNull() }
            if (!query.startsWith("indices=") || indices.size !in 1..40 || indices.any { it == null || run.definition(it) == null }) {
                x.json(400, ApiError("INVALID_IMAGE_REQUEST", "Supply 1–40 card indexes from this run.")); return
            }
            val cards = indices.filterNotNull().distinct().map { it to run.definition(it)!! }
            x.json(200, images.resolve(cards)); return
        }
        if (parts.size == 3 && parts[1] == "cards") {
            val card = parts[2].toIntOrNull()?.let(run::card)
            if (card != null) { x.json(200, card); return }
        }
        x.json(404, ApiError("NOT_FOUND", "No such card or evidence route in this run."))
    }

    private fun staticFile(x: HttpExchange, path: String) {
        if (x.requestMethod != "GET") { x.json(405, ApiError("METHOD_NOT_ALLOWED", "Use GET.")); return }
        val root = assets?.toRealPath()
        val file = root?.resolve(if (path == "/") "index.html" else path.removePrefix("/"))?.normalize()
        if (root == null || file == null || !file.startsWith(root) || !Files.isRegularFile(file) || !file.toRealPath().startsWith(root)) {
            x.json(404, ApiError("NOT_FOUND", "Build the Explorer frontend before starting.")); return
        }
        val contentType = when (file.fileName.toString().substringAfterLast('.')) {
            "html" -> "text/html"; "js" -> "text/javascript"; "css" -> "text/css"; else -> "application/octet-stream"
        }
        x.responseHeaders.set("Content-Type", "$contentType; charset=utf-8")
        x.responseHeaders.set("X-Content-Type-Options", "nosniff")
        x.sendResponseHeaders(200, Files.size(file))
        x.responseBody.use { Files.copy(file, it) }
    }
    override fun close() { server.stop(0); worker.shutdownNow(); requests.shutdownNow() }
}

fun serveExplorer(args: List<String>) {
    require(args.size == 2) { "Usage: explorer <frontend-dist-directory> <port>" }
    val assets = Path.of(args[0])
    require(Files.isRegularFile(assets.resolve("index.html"))) { "Frontend build missing; run scripts/explorer.ps1" }
    val port = args[1].toInt()
    require(port in 1024..65535) { "Port must be 1024..65535" }
    println("Loading app-stable catalog...")
    val server = try { ExplorerServer(Catalog(), port, assets) }
        catch (e: BindException) { throw IllegalArgumentException("Port $port is already in use. Stop the service or choose another port.", e) }
    Runtime.getRuntime().addShutdownHook(Thread { server.close() })
    server.start()
    println("Explorer ready: http://127.0.0.1:$port - Ctrl+C to stop")
    CountDownLatch(1).await()
}
