plugins {
    alias(libs.plugins.android.library) apply false
    // Declared here so the Kotlin that AGP's built-in Kotlin support compiles
    // the SDK with is aligned to this version, the same one the tools use.
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.maven.publish) apply false
    alias(libs.plugins.spotless)
}

// One formatter for every Kotlin file in the repository, build scripts
// included. `./gradlew spotlessApply` fixes what `spotlessCheck` reports.
spotless {
    kotlin {
        target("canopy/src/**/*.kt", "canopy-ui/src/**/*.kt", "tools/src/**/*.kt")
        ktfmt(libs.versions.ktfmt.get()).kotlinlangStyle()
    }

    kotlinGradle {
        target(
            "*.gradle.kts",
            "gradle/*.gradle.kts",
            "canopy/*.gradle.kts",
            "canopy-ui/*.gradle.kts",
            "tools/*.gradle.kts",
        )
        ktfmt(libs.versions.ktfmt.get()).kotlinlangStyle()
    }
}
