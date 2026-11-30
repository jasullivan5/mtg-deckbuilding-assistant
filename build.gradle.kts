import java.security.MessageDigest

plugins {
    id("buildsrc.convention.kotlin-jvm")
    alias(libs.plugins.kotlinPluginSerialization)
    application
}

dependencies {
    implementation(project(":mtg-sdk"))
    implementation(project(":mtg-sdk-tooling"))
    implementation(project(":mtg-sets"))
    implementation(project(":rules-engine"))
    implementation(project(":mtg-search"))
    implementation(libs.kotlinxSerialization)
    implementation(libs.classgraph)
    testImplementation(testFixtures(project(":rules-engine")))
    testImplementation(libs.kotestRunner)
    testImplementation(libs.kotestAssertions)
}

application {
    mainClass.set("dev.mtg.assistant.MainKt")
    applicationName = "mtg-assistant"
    applicationDefaultJvmArgs = listOf("-Xmx1g", "-XX:ActiveProcessorCount=4")
}

// Capture the actual clean engine build, not a separately approved dependency pin.
fun engineGit(vararg args: String): String {
    val process = ProcessBuilder(listOf("git", "-C", rootProject.rootDir.absolutePath) + args)
        .redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader(Charsets.UTF_8).readText().trimEnd()
    check(process.waitFor() == 0) { output }
    return output
}
val engineRevision = engineGit("rev-parse", "HEAD")
fun verifyEngineUnchanged() {
    check(engineGit("rev-parse", "HEAD") == engineRevision && engineGit("status", "--porcelain").isEmpty()) {
        "Engine changed during the build; preserve the work and rerun against one clean revision"
    }
}
val engineImplementation = engineGit("ls-tree", "-r", "HEAD").lineSequence()
    .filter { it.substringAfter('\t') !in setOf("AGENTS.md", "README.md") && !it.substringAfter('\t').startsWith(".github/") }.joinToString("\n", postfix = "\n")
val engineImplementationSha256 = MessageDigest.getInstance("SHA-256")
    .digest(engineImplementation.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
val generatedEngineResources = layout.buildDirectory.dir("generated/engine-resources")
val applicationGit = ProcessBuilder("git", "-C", projectDir.absolutePath, "rev-parse", "HEAD").start()
val applicationCommit = applicationGit.inputStream.bufferedReader().readText().trim()
check(applicationGit.waitFor() == 0) { "Cannot record application revision" }
val applicationStatus = ProcessBuilder("git", "-C", projectDir.absolutePath, "status", "--porcelain").start()
val applicationDirty = applicationStatus.inputStream.bufferedReader().readText().isNotBlank()
check(applicationStatus.waitFor() == 0) { "Cannot record application source state" }
val applicationRevision = applicationCommit + if (applicationDirty) "+dirty" else ""
val recordEngineBuild by tasks.registering {
    val fidelitySource = file("src/main/kotlin/server/FidelityPilot.kt").readText().replace("\r\n", "\n")
    val fidelityHash = MessageDigest.getInstance("SHA-256").digest(fidelitySource.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    inputs.property("fidelityHarness", fidelityHash)
    val challengeSource = file("src/main/kotlin/server/SacrificeChallenge.kt").readText().replace("\r\n", "\n")
    val challengeHash = MessageDigest.getInstance("SHA-256").digest(challengeSource.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    inputs.property("challengeHarness", challengeHash)
    val activationCostSources = listOf("src/main/kotlin/coverage/ActivationCostModel.kt", "src/main/kotlin/server/ActivationCostFidelity.kt", "src/main/kotlin/server/ActivationCostExecution.kt", "src/main/kotlin/server/LabExecution.kt")
        .joinToString("\n") { path -> path + "\n" + file(path).readText().replace("\r\n", "\n") }
    val activationCostHash = MessageDigest.getInstance("SHA-256").digest(activationCostSources.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    inputs.property("activationCostHarness", activationCostHash)
    val costBoundarySources=listOf("src/main/kotlin/server/CostPaymentBoundary.kt","src/main/kotlin/server/CostExamination.kt","src/main/kotlin/server/LabExecution.kt")
        .joinToString("\n") { path->path+"\n"+file(path).readText().replace("\r\n","\n") }
    val costBoundaryHash=MessageDigest.getInstance("SHA-256").digest(costBoundarySources.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    inputs.property("costBoundaryHarness",costBoundaryHash)
    inputs.property("engineRevision", engineRevision)
    inputs.property("engineImplementationSha256", engineImplementationSha256)
    inputs.property("applicationRevision", applicationRevision)
    inputs.property("mode", System.getenv("ARGENTUM_CANDIDATE_REVISION")?.let { "candidate" } ?: "app-stable")
    outputs.dir(generatedEngineResources)
    doLast {
        verifyEngineUnchanged()
        val output = generatedEngineResources.get().file("engine-build.properties").asFile
        output.parentFile.mkdirs()
        output.writeText("revision=$engineRevision\nimplementationSha256=$engineImplementationSha256\nmode=${inputs.properties["mode"]}\n")
        output.resolveSibling("application-build.properties").writeText("revision=$applicationRevision\n")
        output.resolveSibling("fidelity-harness.properties").writeText("sha256=$fidelityHash\n")
        output.resolveSibling("challenge-harness.properties").writeText("sha256=$challengeHash\n")
        output.resolveSibling("activation-cost-harness.properties").writeText("sha256=$activationCostHash\n")
        output.resolveSibling("cost-boundary-harness.properties").writeText("sha256=$costBoundaryHash\n")
    }
}
sourceSets.main { resources.srcDir(generatedEngineResources) }
tasks.processResources {
    dependsOn(recordEngineBuild)
    // Existing review sources travel with installed builds; presentation checks their recorded hashes.
    from("src/test/resources") {
        include("cards/*-source.json", "cards/*-rulings.json", "fidelity/source-sacrifice/*.json", "fidelity/sacrifice-challenge/*.json", "fidelity/activation-cost/*.json", "fidelity/cost-examination/*.json", "fidelity/cost-examination/*.gz")
        into("retained-evidence")
    }
    from("docs/evidence/cross-card-death-native.json") { into("retained-evidence") }
}
tasks.jar { doFirst { verifyEngineUnchanged() } }

// Stock Windows SET assignments break when the checkout path contains '&'.
tasks.startScripts {
    doLast {
        windowsScript.writeText(windowsScript.readText()
            .replace(Regex("(?m)^set ([A-Z_]+=[^\\r\\n]*)"), "set \"$1\"")
            .replace("do set APP_HOME=%%~fi", "do set \"APP_HOME=%%~fi\""))
    }
}

tasks.test {
    doFirst { verifyEngineUnchanged() }
    doLast { verifyEngineUnchanged() }
    systemProperty("assistant.projectRoot", projectDir.absolutePath)
    // Frozen reviews are runtime test inputs; edits must invalidate Gradle test caching.
    inputs.dir(layout.projectDirectory.dir("src/test/resources/regression")).withPathSensitivity(PathSensitivity.RELATIVE)
    // Archived authoritative source snapshots are assertions in extension integration tests.
    inputs.dir(layout.projectDirectory.dir("src/test/resources")).withPathSensitivity(PathSensitivity.RELATIVE)
    // The source-text facade guard must rerun even when a source edit leaves bytecode unchanged.
    inputs.dir(layout.projectDirectory.dir("src/main/kotlin/extensions")).withPathSensitivity(PathSensitivity.RELATIVE)
    // HTTP/CLI parity holds the expanded catalog and two full reports in the same test JVM.
    maxHeapSize = "2g"
    jvmArgs("-XX:ActiveProcessorCount=4")
    testLogging { events("passed", "failed", "skipped") }
}

// Full compilation keeps this small module independent of stale incremental symbols
// observed after native-serialization changes during development.
// Upstream compilation/caching remains untouched.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    incremental = false
}
