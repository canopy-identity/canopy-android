package com.canopyio.tools

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerateTest {
    private fun conformance(directory: File, source: String) =
        Artifact(
            name = "out.json",
            output = File(directory, "out.json"),
            source = source,
            canonicalSource = "https://example.test/session.json",
            schemas = null,
            staleAdvice = "",
        )

    @Test
    fun checkSkipsAnUnreachableSourceAndSucceeds() {
        val directory = Files.createTempDirectory("generate").toFile()
        val artifact = conformance(directory, File(directory, "missing.json").path)

        assertEquals(0, run(listOf(artifact), checkOnly = true))
    }

    @Test
    fun generateFailsOnAnUnreachableSource() {
        val directory = Files.createTempDirectory("generate").toFile()
        val artifact = conformance(directory, File(directory, "missing.json").path)

        assertEquals(1, run(listOf(artifact), checkOnly = false))
    }

    @Test
    fun checkPassesAfterGenerateAndFailsWhenTheFileIsStale() {
        val directory = Files.createTempDirectory("generate").toFile()
        val source = File(directory, "source.json").apply { writeText("""{"version":1}""") }
        val artifact = conformance(directory, source.path)

        assertEquals(0, run(listOf(artifact), checkOnly = false))
        assertEquals("{\n  \"version\": 1\n}\n", artifact.output.readText())
        assertEquals(0, run(listOf(artifact), checkOnly = true))

        source.writeText("""{"version":2}""")

        assertEquals(1, run(listOf(artifact), checkOnly = true))
    }

    @Test
    fun overridesReplaceTheSourceButNotTheCanonicalUrl() {
        val root = Files.createTempDirectory("generate").toFile()

        File(root, "tools").mkdirs()
        File(root, "tools/sources.json")
            .writeText(
                """{"openapi":[{"url":"https://example.test/a.json","override":"A_URL",
                   "output":"a.kt","schemas":["ADto"]}],"conformance":[]}"""
            )

        val artifact = loadArtifacts(root, mapOf("A_URL" to "/local/a.json")).single()

        assertEquals("/local/a.json", artifact.source)
        assertEquals("https://example.test/a.json", artifact.canonicalSource)
        assertTrue(artifact.output.path.endsWith("a.kt"))
    }

    @Test
    fun aPublicMapNeedsAPublicFileAndAPublicFileAPublicMap() {
        val root = Files.createTempDirectory("generate").toFile()

        File(root, "tools").mkdirs()
        File(root, "tools/sources.json")
            .writeText(
                """{"openapi":[{"url":"https://example.test/a.json","override":"A_URL",
                   "output":"a.kt","schemas":["ADto"],"public":{"ADto":"A"}}],"conformance":[]}"""
            )

        assertThrows(ConfigurationException::class.java) { loadArtifacts(root, emptyMap()) }
    }

    @Test
    fun bothFilesAreWrittenAndChecked() {
        val (artifact, _) = portal(handWritten = null)

        assertEquals(0, run(listOf(artifact), checkOnly = false))
        assertTrue(artifact.output.readText().contains("package com.canopyio.generated\n"))
        assertTrue(artifact.publicOutput!!.readText().contains("package com.canopyio\n"))
        assertEquals(0, run(listOf(artifact), checkOnly = true))

        artifact.publicOutput.appendText("// edited\n")

        assertEquals(1, run(listOf(artifact), checkOnly = true))
    }

    @Test
    fun aPublicNameAHandWrittenTypeHoldsStops() {
        val (artifact, source) =
            portal(handWritten = "package com.canopyio\n\npublic class Theme\n")

        assertEquals(
            "src/a/PublicSchemas.kt would declare Theme in com.canopyio, which " +
                "com/canopyio/Theme.kt declares by hand; give the schema another name in the " +
                "public map of tools/sources.json",
            clash(artifact, produce(artifact), HashMap()),
        )
        assertEquals(1, run(listOf(artifact), checkOnly = false))
        assertFalse(artifact.publicOutput!!.exists())
        assertTrue(source.isFile)
    }

    /**
     * An artifact whose public type `Theme` is written into a source tree laid out as the SDK's,
     * beside a hand-written `Theme.kt` holding [handWritten] when it is given.
     */
    private fun portal(handWritten: String?): Pair<Artifact, File> {
        val root = Files.createTempDirectory("generate").toFile()
        val generated = File(root, "src/com/canopyio/generated").apply { mkdirs() }
        val source =
            File(root, "spec.json").apply {
                writeText(
                    """{"components":{"schemas":{"ThemeDto":{"type":"object","properties":{
                        "a":{"type":"string"}}},"LoginDto":{"type":"object","properties":{
                        "b":{"type":"string"}}}}}}"""
                )
            }

        if (handWritten != null) {
            File(generated.parentFile, "Theme.kt").writeText(handWritten)
        }

        val artifact =
            Artifact(
                name = "src/a/Schemas.kt",
                output = File(generated, "Schemas.kt"),
                source = source.path,
                canonicalSource = "https://example.test/spec.json",
                schemas = listOf("ThemeDto", "LoginDto"),
                publicNames = mapOf("ThemeDto" to "Theme"),
                publicOutput = File(generated, "PublicSchemas.kt"),
                publicName = "src/a/PublicSchemas.kt",
                staleAdvice = "",
            )

        return artifact to source
    }
}
