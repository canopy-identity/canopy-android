pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // Every repository is declared here, so no module can quietly add another.
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS

    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "canopy-android"

// The SDK, published to Maven Central.
include(":canopy")

// The Embedded Sign-In Form, drawn with Jetpack Compose, published beside the
// SDK. It depends on the SDK; the SDK never depends on it.
include(":canopy-ui")

// The code generator, never published: an app that installs the SDK never
// resolves it or anything it depends on.
include(":tools")
