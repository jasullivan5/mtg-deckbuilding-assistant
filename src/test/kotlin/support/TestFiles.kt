package dev.mtg.assistant

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import io.kotest.matchers.shouldBe

/** One Gradle-supplied application root; tests do not guess from the working directory. */
internal object TestFiles {
    val root: Path = Path.of(System.getProperty("assistant.projectRoot", ".")).toAbsolutePath().normalize()
    fun fixture(relative: String): Path = root.resolve("src/test/resources").resolve(relative)
    fun engineSource(relative: String): Path {
        val engine = System.getenv("ARGENTUM_ENGINE_DIR")?.let(Path::of) ?: root.parent.resolve("argentum-engine")
        val source = engine.resolve(relative)
        if (Files.isRegularFile(source)) return source
        // Some historical fixture paths used Windows-insensitive filename casing. Callers still verify the exact bytes.
        return Files.list(source.parent).use { siblings ->
            siblings.filter { it.fileName.toString().equals(source.fileName.toString(), ignoreCase = true) }
                .filter { Files.isRegularFile(it) }.toList().single()
        }
    }
    fun slug(name: String): String = name.lowercase().replace("'", "").replace(Regex("[^a-z0-9]+"), "-").trim('-')

    /** A receipt refers to its source revision. Current structural controls exercise the live definition separately. */
    fun verifyHistoricalNativeSource(receipt: JsonObject, row: JsonObject) {
        val revision = receipt.getValue("engine").jsonPrimitive.content
        val expected = row.getValue("nativeLfSha256").jsonPrimitive.content
        require(revision.matches(Regex("[0-9a-f]{40}")) && expected.matches(Regex("[0-9a-f]{64}")))
        if (!EngineBuild.evidenceCompatible(revision)) return
        val source = Files.readString(engineSource(row.getValue("nativePath").jsonPrimitive.content)).replace("\r\n", "\n")
        MessageDigest.getInstance("SHA-256").digest(source.toByteArray()).joinToString("") { "%02x".format(it) } shouldBe expected
    }
}
