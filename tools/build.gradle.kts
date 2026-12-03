// The tools this repository is maintained with. A separate module from the
// SDK, never published, so nothing here is ever resolved by an app that
// installs the SDK.
//
//   ./gradlew :tools:generate                  write the generated files
//   ./gradlew :tools:generate --args=--check   fail if a committed one is stale

plugins { alias(libs.plugins.kotlin.jvm) }

kotlin { compilerOptions { allWarningsAsErrors = true } }

dependencies {
    // Formats the generated Kotlin exactly as `spotlessCheck` would, so a
    // generated file passes the formatting check the day it is written.
    implementation(libs.ktfmt)

    testImplementation(libs.junit)
}

tasks.register<JavaExec>("generate") {
    group = "canopy"
    description =
        "Writes the generated API types and the session conformance cases " +
            "(--args=--check verifies them instead)."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "com.canopyio.tools.GenerateKt"
    // The generator reads tools/sources.json and writes paths relative to
    // the repository root.
    workingDir = rootDir
}
