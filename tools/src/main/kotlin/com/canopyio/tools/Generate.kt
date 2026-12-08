// Generates the files this repository keeps in step with what Canopy
// publishes: Kotlin types for the OpenAPI schemas listed in tools/sources.json
// and those they refer to, written into
// canopy/src/main/kotlin/com/canopyio/generated/ (the internal types in package
// com.canopyio.generated, and the public ones, in a file of their own, in
// package com.canopyio), and the conformance cases, written into
// canopy/src/test/resources/.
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
    /**
     * The Kotlin name of each schema emitted as a public type, by schema, with the prefix rules
     * [KotlinEmitter] describes. Every schema these refer to is public too.
     */
    val publicNames: Map<String, String> = emptyMap(),
    /**
     * The file the public types are written to, in package [KotlinEmitter.PUBLIC_PACKAGE]; set
     * exactly when [publicNames] is not empty.
     */
    val publicOutput: File? = null,
    /** [publicOutput], repository-relative, for messages. */
    val publicName: String? = null,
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
    // The generated files of each package, so a name two of them declare is caught here.
    val declaredBy = HashMap<String, String>()

    for (artifact in artifacts) {
        val produced =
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

        val clash = clash(artifact, produced, declaredBy)

        if (clash != null) {
            printError("✗ generate: $clash")

            return 1
        }

        val outputs = buildList {
            add(Triple(artifact.name, artifact.output, produced.content))

            if (artifact.publicOutput != null && produced.publicContent != null) {
                add(
                    Triple(
                        artifact.publicName ?: artifact.publicOutput.path,
                        artifact.publicOutput,
                        produced.publicContent,
                    )
                )
            }
        }

        for ((name, output, content) in outputs) {
            if (!checkOnly) {
                try {
                    output.parentFile.mkdirs()
                    output.writeText(content)
                } catch (error: IOException) {
                    printError("✗ generate: could not write $name\n  ${error.message}")

                    return 1
                }

                val lines = content.count { it == '\n' }

                printOutput("✓ generated $name ($lines lines) from ${artifact.source}")

                continue
            }

            if (!output.isFile) {
                printError("✗ generate --check: $name is missing. Run `./gradlew :tools:generate`.")
                failed = true

                continue
            }

            if (output.readText() != content) {
                printError(
                    "✗ generate --check: $name is stale: what Canopy publishes no longer " +
                        "matches the committed file.\n\n" +
                        "  Run `./gradlew :tools:generate` and commit the result. " +
                        artifact.staleAdvice
                )
                failed = true

                continue
            }

            printOutput("✓ generate --check: committed $name matches ${artifact.source}")
        }
    }

    return if (failed) 1 else 0
}

/**
 * Why the types [produced] declares cannot compile beside what is declared already, or `null`. The
 * internal types share one package with every other generated file's; the public ones share
 * [KotlinEmitter.PUBLIC_PACKAGE] with the SDK's hand-written types as well, which are read from the
 * source tree the public file sits in.
 */
fun clash(artifact: Artifact, produced: Produced, declaredBy: HashMap<String, String>): String? {
    val publicFile = artifact.publicName ?: artifact.publicOutput?.path
    val declared =
        produced.typeNames
            .filter { it !in produced.publicTypeNames }
            .map {
                "${KotlinEmitter.PACKAGE}.$it" to artifact.name
            } +
            produced.publicTypeNames.map {
                "${KotlinEmitter.PUBLIC_PACKAGE}.$it" to (publicFile ?: artifact.name)
            }

    if (produced.publicTypeNames.isNotEmpty() && artifact.publicOutput != null) {
        val handWritten = handWrittenTypes(artifact.publicOutput)

        for (name in produced.publicTypeNames) {
            val file = handWritten[name]

            if (file != null) {
                return "$publicFile would declare $name in ${KotlinEmitter.PUBLIC_PACKAGE}, " +
                    "which $file declares by hand; give the schema another name in the public " +
                    "map of tools/sources.json"
            }
        }
    }

    for ((qualified, file) in declared) {
        val other = declaredBy[qualified]

        if (other != null) {
            return "$file and $other both declare $qualified; give one a name in the public " +
                "map of tools/sources.json"
        }

        declaredBy[qualified] = file
    }

    return null
}

/**
 * The top-level types the Kotlin sources beside [publicOutput] declare by hand in
 * [KotlinEmitter.PUBLIC_PACKAGE], by name, each with the file that declares it. The sources are the
 * tree [publicOutput]'s directory belongs to (the directory of [KotlinEmitter.PACKAGE] under its
 * source root), less that directory, which holds only generated files.
 */
fun handWrittenTypes(publicOutput: File): Map<String, String> {
    val generated = publicOutput.absoluteFile.parentFile
    var root: File = generated

    repeat(KotlinEmitter.PACKAGE.split('.').size) {
        root = root.parentFile ?: return emptyMap()
    }

    val declaration =
        Regex(
            "^(?:@\\w+\\s+)*(?:(?:public|internal|private|sealed|data|enum|value|abstract|" +
                "open|annotation|fun)\\s+)*(?:class|interface|object|typealias)\\s+(\\w+)"
        )
    val found = sortedMapOf<String, String>()

    root
        .walkTopDown()
        .filter { it.isFile && it.extension == "kt" && it.parentFile != generated }
        .forEach { file ->
            val lines = file.readLines()

            if (lines.none { it.trim() == "package ${KotlinEmitter.PUBLIC_PACKAGE}" }) {
                return@forEach
            }

            for (line in lines) {
                val name = declaration.find(line)?.groupValues?.get(1) ?: continue

                found.putIfAbsent(name, file.relativeTo(root).path)
            }
        }

    return found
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
                publicNames = publicNames(entry),
                publicOutput = optionalField(entry, "public_output")?.let { File(root, it) },
                publicName = optionalField(entry, "public_output"),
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
                    "Canopy changed what a client must do: run the suite, and make the SDK " +
                        "answer the new cases before releasing.",
            )
    }

    for (artifact in artifacts) {
        if (artifact.publicNames.isEmpty() != (artifact.publicOutput == null)) {
            throw ConfigurationException(
                "${artifact.name}: an entry gives \"public\" and \"public_output\" together, " +
                    "or neither"
            )
        }
    }

    val names = artifacts.flatMap { listOfNotNull(it.name, it.publicName) }

    if (names.toSet().size != names.size) {
        throw ConfigurationException("two entries write the same file")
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

private fun optionalField(entry: Json, key: String): String? {
    val value = entry[key] ?: return null

    return (value as? Json.Text)?.value
        ?: throw ConfigurationException("an entry's \"$key\" is not a string")
}

private fun schemaNames(entry: Json): List<String> {
    val value = entry["schemas"] as? Json.Array ?: throw ConfigurationException("no \"schemas\"")

    return value.elements.map {
        (it as? Json.Text)?.value ?: throw ConfigurationException("a schema name is not a string")
    }
}

/**
 * What [produce] made: the file's content, the public types' file's content when there is one, and
 * the Kotlin type names they declare, all of them and the public ones.
 */
class Produced(
    val content: String,
    val typeNames: List<String>,
    val publicContent: String? = null,
    val publicTypeNames: List<String> = emptyList(),
)

private fun publicNames(entry: Json): Map<String, String> {
    val value = entry["public"] ?: return emptyMap()

    if (value !is Json.Object) {
        throw ConfigurationException("\"public\" is not an object")
    }

    return value.members.associate { (key, name) ->
        key to
            ((name as? Json.Text)?.value
                ?: throw ConfigurationException("a public name is not a string"))
    }
}

/** The content of an artifact's file, generated from its source. */
fun produce(artifact: Artifact): Produced {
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
        return Produced(document.formatted(), emptyList())
    }

    val emitter = KotlinEmitter(document, artifact.schemas, artifact.publicNames)
    val header = kotlinHeader(artifact.canonicalSource)

    return Produced(
        emitter.emit(header),
        emitter.typeNames,
        emitter.emitPublic(header),
        emitter.publicTypeNames,
    )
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
    |// schemas listed in tools/sources.json and every schema they refer to. Edit the API, not this
    |// file: `./gradlew :tools:generate --args=--check` fails when it is stale, so a hand edit is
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
