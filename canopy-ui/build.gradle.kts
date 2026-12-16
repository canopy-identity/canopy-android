import com.vanniktech.maven.publish.AndroidSingleVariantLibrary
import com.vanniktech.maven.publish.DeploymentValidation
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.SourcesJar
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// The Embedded Sign-In Form for Android, drawn with Jetpack Compose: the
// library published to Maven Central as com.canopy-io:canopy-android-ui. It
// depends on the SDK (the canopy module); the SDK never depends on it, so an
// app that signs in through the hosted login alone never resolves Compose.

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.maven.publish)
}

// Released together with the SDK, under the same version, read from the same
// place (canopy/build.gradle.kts says why).
val sdkVersion: String =
    providers
        .fileContents(
            rootProject.layout.projectDirectory.file(
                "canopy/src/main/kotlin/com/canopyio/CanopySdk.kt"
            )
        )
        .asText
        .map { source ->
            Regex("""public const val VERSION: String = "([^"]+)"""")
                .find(source)
                ?.groupValues
                ?.get(1) ?: error("CanopySdk.kt does not declare VERSION")
        }
        .get()

android {
    namespace = "com.canopyio.ui"

    // As the SDK: what Compose and AndroidX Browser need, and no more.
    compileSdk = 36

    defaultConfig {
        // The SDK's own minimum, so an app that installs one can install both.
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // As the SDK (canopy/build.gradle.kts says why).
        warningsAsErrors = true
        abortOnError = true
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency")
    }

    testOptions {
        // The view models' tests run on the JVM; an Android call they reach
        // returns its default rather than throwing.
        unitTests.isReturnDefaultValues = true
    }

    sourceSets {
        // The Direct API conformance cases, generated into the SDK's tests,
        // replayed here through the form's model.
        getByName("test") {
            resources.directories.add("../canopy/src/test/resources")
            kotlin.directories.add("../canopy/src/test/kotlin/com/canopyio/support")
        }
    }
}

kotlin {
    // As the SDK (canopy/build.gradle.kts says why).
    explicitApi()

    coreLibrariesVersion = libs.versions.kotlinStdlib.get()

    compilerOptions {
        languageVersion = KotlinVersion.KOTLIN_2_3
        apiVersion = KotlinVersion.KOTLIN_2_3
        allWarningsAsErrors = true
    }
}

// The unit tests replay conformance cases through the real CanopyDirectClient,
// whose test constructor and transport are internal to the SDK, and build its
// configuration types from recorded JSON, which only the SDK can. They read the
// SDK's internals as its own tests do, and compile the SDK's replay support
// (android.sourceSets above) with them. The debug variant's state catalog
// (src/debug) builds the same types from recorded JSON. The library itself,
// the release variant that is published, reads only the SDK's public API, and
// compiling it (`assembleRelease`, run in CI) fails on any internal read.
tasks.withType<KotlinCompile>().configureEach {
    if (name.contains("UnitTest") || name == "compileDebugKotlin") {
        friendPaths.from(libraries)
    } else {
        // The guard: a compilation given no friend path above reads the SDK's
        // public API only, and fails here if anything hands it one.
        val friends = friendPaths
        val compilation = name

        doFirst {
            if (!friends.isEmpty) {
                throw GradleException(
                    "$compilation reads the SDK's internals (friend paths: ${friends.files}); " +
                        "only the unit tests and the debug catalog may."
                )
            }
        }
    }
}

dependencies {
    // The library's own runtime dependencies go here, and each one, with
    // everything it requires, must also be in runtime-dependencies.txt or
    // `checkRuntimeDependencies` fails.
    api(project(":canopy"))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.activity)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
    // The screen snapshots only (below).
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.androidx.compose.ui.test.junit4)
}

// The screen snapshots: every state the catalog lists, drawn by the real views and compared with
// the approved images. They run only when snapshots/snapshots.sh names a mode
// (`-Pcanopy.snapshots.mode`), and then alone; every other test run leaves them out, so
// `./gradlew test` draws nothing. The script's other properties reach the tests as system
// properties of the same names.
val snapshotMode = providers.gradleProperty("canopy.snapshots.mode")
val snapshotProperties =
    listOf("images", "fixtures", "failures", "renderedWith").associate { name ->
        "canopy.snapshots.$name" to providers.gradleProperty("canopy.snapshots.$name")
    }
val robolectricVersion = libs.versions.robolectric.get()
val roborazziVersion = libs.versions.roborazzi.get()

tasks.withType<Test>().configureEach {
    if (!snapshotMode.isPresent) {
        exclude("**/ScreenSnapshot*")

        return@configureEach
    }

    filter.includeTestsMatching("com.canopyio.ui.ScreenSnapshot*")
    systemProperty("canopy.snapshots.mode", snapshotMode.get())
    snapshotProperties.forEach { (name, value) -> value.orNull?.let { systemProperty(name, it) } }
    // What drew the images, for rendered-with.txt.
    systemProperty("canopy.snapshots.robolectric", robolectricVersion)
    systemProperty("canopy.snapshots.roborazzi", roborazziVersion)
    // Robolectric's native graphics (ScreenSnapshotTest) through the platform's hardware
    // renderer, as a device draws, so shadows and clipped layers are drawn.
    systemProperty("robolectric.pixelCopyRenderMode", "hardware")
    systemProperty("java.awt.headless", "true")
    maxHeapSize = "2g"
    // The images are written outside the build, so every run draws them again.
    outputs.upToDateWhen { false }
}

mavenPublishing {
    configure(
        AndroidSingleVariantLibrary(
            javadocJar = JavadocJar.Empty(),
            sourcesJar = SourcesJar.Sources(),
            variant = "release",
        )
    )

    publishToMavenCentral(
        automaticRelease = true,
        validateDeployment = DeploymentValidation.PUBLISHED,
    )
    signAllPublications()

    coordinates(
        providers.gradleProperty("canopy.group").get(),
        providers.gradleProperty("canopy.uiArtifact").get(),
        sdkVersion,
    )

    pom {
        name = "Canopy Embedded Sign-In Form for Android"
        description =
            "Canopy's sign-in form for Android apps, drawn with Jetpack Compose over the " +
                "Canopy SDK's Direct API client."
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

// Every module an app inherits by installing the form, compared with the
// checked-in allowlist (runtime-dependencies.gradle.kts at the root says how).
apply(from = rootProject.file("gradle/runtime-dependencies.gradle.kts"))
