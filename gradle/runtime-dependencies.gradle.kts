import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult

// Every module an app inherits by installing a published library, compared
// with the allowlist checked in beside its build file
// (`<module>/runtime-dependencies.txt`). Anything a library depends on is
// resolved into every app that installs it, so a dependency is added on
// purpose, in the allowlist, or not at all. Applied by each published module.
val checkRuntimeDependencies =
    tasks.register("checkRuntimeDependencies") {
        group = "verification"
        description = "Fails if the published library's runtime dependencies leave the allowlist."

        val allowlistFile = layout.projectDirectory.file("runtime-dependencies.txt")
        val allowlistName = "${project.name}/runtime-dependencies.txt"
        val root =
            configurations.named("releaseRuntimeClasspath").flatMap {
                it.incoming.resolutionResult.rootComponent
            }

        inputs.file(allowlistFile)

        doLast {
            val allowed =
                allowlistFile.asFile
                    .readLines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("#") }
                    .toSortedSet()
            val resolved = sortedSetOf<String>()
            val seen = mutableSetOf<ResolvedComponentResult>()
            val queue = ArrayDeque(listOf(root.get()))

            while (queue.isNotEmpty()) {
                val component = queue.removeFirst()

                if (!seen.add(component)) {
                    continue
                }

                val id = component.id

                if (id is ModuleComponentIdentifier) {
                    resolved += "${id.group}:${id.module}:${id.version}"
                }

                component.dependencies.filterIsInstance<ResolvedDependencyResult>().forEach {
                    queue += it.selected
                }
            }

            val added = resolved - allowed
            val removed = allowed - resolved

            if (added.isNotEmpty() || removed.isNotEmpty()) {
                throw GradleException(
                    buildString {
                        appendLine(
                            "The published library's runtime dependencies differ from " +
                                "$allowlistName."
                        )
                        added.forEach { appendLine("  not allowed: $it") }
                        removed.forEach { appendLine("  allowed but not resolved: $it") }
                        append(
                            "Every app that installs the library inherits these. Change the " +
                                "allowlist only on purpose."
                        )
                    }
                )
            }

            println(
                "confirmed: runtime dependencies match the allowlist: ${resolved.joinToString()}"
            )
        }
    }

tasks.named("check") { dependsOn(checkRuntimeDependencies) }
