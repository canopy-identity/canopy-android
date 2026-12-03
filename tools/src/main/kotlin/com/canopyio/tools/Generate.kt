// Generates the files this repository keeps in step with what Canopy
// publishes: Kotlin types for the OpenAPI schemas listed in tools/sources.json,
// written into canopy/src/main/kotlin/com/canopyio/generated/, and the session
// conformance cases, written into canopy/src/test/resources/.
//
// Each is read from the URL Canopy publishes it at rather than vendored,
// because this repository is separate from the API's. A copy made by hand or
// by a job is a second version of the truth that can fall behind the first;
// the URL is the one customers get.
//
// The output IS committed. The repository builds without network access, a
// reader can see the types without running anything, and a diff of these
// files is a readable record of what changed in the API. The `--check` mode
// keeps that honest: CI regenerates and fails when a committed file no longer
// matches what is published.
//
//   ./gradlew :tools:generate                  write the files
//   ./gradlew :tools:generate --args=--check   fail if a committed file is stale
//
// Each source has its own override (named in tools/sources.json), a URL or a
// local path, which is how you develop against an unreleased API.

package com.canopyio.tools

import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlin.system.exitProcess

/** One file this tool keeps in step with something Canopy publishes. */
data class Artifact(
    /** Repository-relative, for messages. */
    val name: String,
    val output: File,
    /** Where it is read from this run: the override when one is set. */
    val source: String,
    /** The canonical URL, which is what a generated header names. */
    val canonicalSource: String,
    /** The schemas to generate, or null for a conformance file copied as it is. */
    val schemas: List<String>?,
    /** What to do when the file is stale, beyond regenerating. */
    val staleAdvice: String,
)

/**
 * A source could not be read: no answer, a failure status, a missing file, or content that is not
 * JSON. A missing precondition, not a sign that the API changed.
 */
class UnreachableException(val reason: String) : Exception(reason)

/** tools/sources.json describes something the tool cannot do. */
class ConfigurationException(message: String) : Exception(message)

fun main(args: Array<String>) {
    val checkOnly = "--check" in args
    val root = File(".").canonicalFile
    val artifacts =
        try {
            loadArtifacts(root, System.getenv())
        } catch (error: Exception) {
            printError("✗ generate: could not read tools/sources.json\n  ${error.message}")
            exitProcess(1)
        }

    exitProcess(run(artifacts, checkOnly))
}

/** Generates or checks every artifact, and returns the exit status. */
fun run(artifacts: List<Artifact>, checkOnly: Boolean): Int {
    var failed = false

    for (artifact in artifacts) {
        val generated =
            try {
                produce(artifact)
            } catch (error: UnreachableException) {
                if (!checkOnly) {
                    printError("✗ generate: could not read ${artifact.source}\n  ${error.reason}")

                    return 1
                }

                // Skipped, loudly. Silence here would read as "the file is current".
                printOutput(
                    "⊘ generate --check: SKIPPED: could not reach ${artifact.source}\n" +
                        "  ${error.reason}\n" +
                        "  The committed ${artifact.name} was NOT verified against it."
                )

                continue
            } catch (error: UnsupportedSchemaException) {
                // The source was read but cannot be turned into the file: a schema
                // uses a construct the generator does not handle. That is a real
                // failure in either mode, never a skip.
                printError(
                    "✗ generate: could not generate ${artifact.name} from ${artifact.source}\n" +
                        "  ${error.message}"
                )

                if (!checkOnly) {
                    return 1
                }

                failed = true

                continue
            }

        if (!checkOnly) {
            try {
                artifact.output.parentFile.mkdirs()
                artifact.output.writeText(generated)
            } catch (error: IOException) {
                printError("✗ generate: could not write ${artifact.name}\n  ${error.message}")

                return 1
            }

            val lines = generated.count { it == '\n' }

            printOutput("✓ generated ${artifact.name} ($lines lines) from ${artifact.source}")

            continue
        }

        if (!artifact.output.isFile) {
            printError(
                "✗ generate --check: ${artifact.name} is missing. Run `./gradlew :tools:generate`."
            )
            failed = true

            continue
        }

        if (artifact.output.readText() != generated) {
            printError(
                "✗ generate --check: ${artifact.name} is stale: what Canopy publishes no longer " +
                    "matches the committed file.\n\n" +
                    "  Run `./gradlew :tools:generate` and commit the result. " +
                    artifact.staleAdvice
            )
            failed = true

            continue
        }

        printOutput("✓ generate --check: committed ${artifact.name} matches ${artifact.source}")
    }

    return if (failed) 1 else 0
}

/** A result, on standard output, flushed so it stays in order with errors in one log. */
fun printOutput(message: String) {
    System.out.println(message)
    System.out.flush()
}

/** A failure, on standard error, as the JavaScript and Swift SDKs' generators write it. */
fun printError(message: String) {
    System.err.println(message)
    System.err.flush()
}

/** The artifacts tools/sources.json lists under [root], with [environment]'s overrides applied. */
fun loadArtifacts(root: File, environment: Map<String, String>): List<Artifact> {
    val list = JsonParser.parse(File(root, "tools/sources.json").readBytes())
    val artifacts = mutableListOf<Artifact>()

    for (entry in entries(list, "openapi")) {
        val url = field(entry, "url")

        artifacts +=
            Artifact(
                name = field(entry, "output"),
                output = File(root, field(entry, "output")),
                source = environment[field(entry, "override")] ?: url,
                canonicalSource = url,
                schemas = schemaNames(entry),
                staleAdvice =
                    "If the API changed in a way that breaks callers, say so in CHANGELOG.md.",
            )
    }

    for (entry in entries(list, "conformance")) {
        val url = field(entry, "url")

        artifacts +=
            Artifact(
                name = field(entry, "output"),
                output = File(root, field(entry, "output")),
                source = environment[field(entry, "override")] ?: url,
                canonicalSource = url,
                schemas = null,
                staleAdvice =
                    "Canopy changed what a session client must do: run the suite, and make the " +
                        "SDK answer the new cases before releasing.",
            )
    }

    val names = artifacts.map { it.name }

    if (names.toSet().size != names.size) {
        throw ConfigurationException("two entries write the same file")
    }

    val typeNames = artifacts.flatMap { it.schemas.orEmpty() }.map(KotlinEmitter::typeName)

    if (typeNames.toSet().size != typeNames.size) {
        throw ConfigurationException("two listed schemas make the same Kotlin type name")
    }

    return artifacts
}

private fun entries(list: Json, key: String): List<Json> {
    val value = list[key] as? Json.Array ?: throw ConfigurationException("\"$key\" is not an array")

    return value.elements
}

private fun field(entry: Json, key: String): String {
    return (entry[key] as? Json.Text)?.value
        ?: throw ConfigurationException("an entry has no string \"$key\"")
}

private fun schemaNames(entry: Json): List<String> {
    val value = entry["schemas"] as? Json.Array ?: throw ConfigurationException("no \"schemas\"")

    return value.elements.map {
        (it as? Json.Text)?.value ?: throw ConfigurationException("a schema name is not a string")
    }
}

/** The content of an artifact's file, generated from its source. */
fun produce(artifact: Artifact): String {
    val bytes = read(artifact.source)
    val document =
        try {
            JsonParser.parse(bytes)
        } catch (error: JsonSyntaxException) {
            throw UnreachableException(error.message ?: "not valid JSON")
        }

    if (artifact.schemas == null) {
        // Re-serialized, so the committed bytes depend on the content alone and
        // not on how the source happened to be formatted.
        return document.formatted()
    }

    return KotlinEmitter(document, artifact.schemas).emit(kotlinHeader(artifact.canonicalSource))
}

/**
 * The header of a generated Kotlin file. It names the canonical URL, never the source actually
 * read: otherwise generating from a local file and checking against the URL would differ over the
 * header alone.
 */
fun kotlinHeader(source: String): String =
    """
    |// GENERATED FILE: do not edit.
    |//
    |// Produced by `./gradlew :tools:generate` from Canopy's published OpenAPI document, for the
    |// schemas listed in tools/sources.json. Edit the API, not this file:
    |// `./gradlew :tools:generate --args=--check` fails when it is stale, so a hand edit is
    |// reverted by the next run.
    |//
    |// Source: $source
    |
    |"""
        .trimMargin() + "\n"

/** The bytes of a source: fetched when it is an `http` or `https` URL, read from disk otherwise. */
fun read(source: String): ByteArray {
    if (!source.startsWith("https://") && !source.startsWith("http://")) {
        val file = File(source)

        if (!file.isFile) {
            throw UnreachableException("no such file: $source")
        }

        return file.readBytes()
    }

    val uri =
        try {
            URI(source)
        } catch (error: Exception) {
            throw UnreachableException("not a valid URL: $source")
        }
    // A new client for each read, with no cache, so a check always compares
    // with what is published now.
    val client =
        HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(30))
            .build()
    val request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(60)).GET().build()
    val response =
        try {
            client.send(request, HttpResponse.BodyHandlers.ofByteArray())
        } catch (error: IOException) {
            throw UnreachableException(error.message ?: error.javaClass.simpleName)
        } catch (error: InterruptedException) {
            throw UnreachableException("interrupted")
        }

    // Any status outside 2xx, a 404 included, means the source could not be
    // read: the same rule as the JavaScript and Swift SDKs' generators.
    if (response.statusCode() !in 200..299) {
        throw UnreachableException("HTTP ${response.statusCode()}")
    }

    return response.body()
}
