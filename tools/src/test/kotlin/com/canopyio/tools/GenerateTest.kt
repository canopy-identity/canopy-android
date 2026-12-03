package com.canopyio.tools

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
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
}
