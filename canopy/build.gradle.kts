import com.vanniktech.maven.publish.AndroidSingleVariantLibrary
import com.vanniktech.maven.publish.DeploymentValidation
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.SourcesJar
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

// The Canopy SDK for Android: the library published to Maven Central as
// com.canopy-io:canopy-android.

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

// The version is written once, in CanopySdk.VERSION, so that the running SDK
// and the published artifact can never name different versions. The release
// workflow refuses a tag that differs from it.
val sdkVersion: String =
    providers
        .fileContents(layout.projectDirectory.file("src/main/kotlin/com/canopyio/CanopySdk.kt"))
        .asText
        .map { source ->
            Regex("""public const val VERSION: String = "([^"]+)"""")
                .find(source)
                ?.groupValues
                ?.get(1) ?: error("CanopySdk.kt does not declare VERSION")
        }
        .get()

android {
    namespace = "com.canopyio"

    // The level an app must compile against to install the SDK: the published
    // AAR records it as its minCompileSdk, and an app compiled against less
    // fails its build. 36 is what AndroidX Browser needs, and the SDK calls
    // nothing newer, so it asks for no more than its dependency does.
    compileSdk = 36

    defaultConfig {
        // Android 7.0, the lowest level Flutter and React Native support, so
        // an app built with either can install the SDK without raising its
        // own minimum. AndroidX Browser (Custom Tabs) and Android Keystore AES
        // keys both need 23.
        minSdk = 24
    }

    compileOptions {
        // Java 17 bytecode, the JDK level the Android Gradle plugin itself
        // requires. An app's build desugars it for every API level above.
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // A lint warning fails the build: a library's warnings become every
        // app's warnings.
        warningsAsErrors = true
        abortOnError = true
        // These two report that a newer Android Gradle plugin or dependency
        // exists. Every version here is pinned on purpose
        // (gradle/libs.versions.toml says how they are chosen), so a new
        // release must not turn an unrelated pull request red.
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency")
    }
}

kotlin {
    // Every public declaration states its visibility and type, so nothing
    // becomes part of the SDK's API by accident.
    explicitApi()

    // An app compiles against the SDK's Kotlin metadata and links its standard
    // library. Compiling to Kotlin 2.3 and declaring stdlib 2.3 lets an app on
    // Kotlin 2.3 or later install the SDK, rather than only apps already on the
    // compiler this repository builds with.
    coreLibrariesVersion = libs.versions.kotlinStdlib.get()

    compilerOptions {
        languageVersion = KotlinVersion.KOTLIN_2_3
        apiVersion = KotlinVersion.KOTLIN_2_3
        allWarningsAsErrors = true
    }
}

dependencies {
    // The SDK's own runtime dependencies go here, and each one must also be in
    // runtime-dependencies.txt or `checkRuntimeDependencies` fails.
    implementation(libs.androidx.browser)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
}

mavenPublishing {
    configure(
        AndroidSingleVariantLibrary(
            javadocJar = JavadocJar.Empty(),
            sourcesJar = SourcesJar.Sources(),
            variant = "release",
        )
    )

    // Uploads through the Central Portal and releases the deployment once
    // Central has validated it, then waits until it is published, so the
    // release workflow fails if Central refuses it.
    publishToMavenCentral(
        automaticRelease = true,
        validateDeployment = DeploymentValidation.PUBLISHED,
    )
    signAllPublications()

    coordinates(
        providers.gradleProperty("canopy.group").get(),
        providers.gradleProperty("canopy.artifact").get(),
        sdkVersion,
    )

    pom {
        name = "Canopy SDK for Android"
        description =
            "The official Kotlin client library for Canopy, hierarchical identity and access " +
                "management for B2B SaaS."
        inceptionYear = "2026"
        url = "https://github.com/canopy-identity/canopy-android"

        licenses {
            license {
                name = "MIT License"
                url = "https://opensource.org/license/mit"
                distribution = "repo"
            }
        }

        developers {
            developer {
                id = "canopy-identity"
                name = "Canopy IO"
                url = "https://canopy-io.com"
            }
        }

        scm {
            url = "https://github.com/canopy-identity/canopy-android"
            connection = "scm:git:https://github.com/canopy-identity/canopy-android.git"
            developerConnection = "scm:git:ssh://git@github.com/canopy-identity/canopy-android.git"
        }
    }
}

// Every module an app inherits by installing the SDK, compared with the
// checked-in allowlist. Anything the SDK depends on is resolved into every app
// that installs it, so a dependency is added on purpose, in the allowlist, or
// not at all.
val checkRuntimeDependencies =
    tasks.register("checkRuntimeDependencies") {
        group = "verification"
        description = "Fails if the published library's runtime dependencies leave the allowlist."

        val allowlistFile = layout.projectDirectory.file("runtime-dependencies.txt")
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
                                "canopy/runtime-dependencies.txt."
                        )
                        added.forEach { appendLine("  not allowed: $it") }
                        removed.forEach { appendLine("  allowed but not resolved: $it") }
                        append(
                            "Every app that installs the SDK inherits these. Change the " +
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
