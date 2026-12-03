# Canopy SDK for Android

The official Kotlin client library for [Canopy](https://canopy-io.com), hierarchical identity and access management for B2B SaaS.

## Status

In development, and not yet ready for production use. Versions stay below 1.0 while the SDK takes shape, and a minor version may change what callers write.

What exists today is the library itself: the `canopy` Android library, whose only public declaration is `CanopySdk.VERSION`, and the tooling that keeps it in step with Canopy's API. Signing a person in, holding their session and checking their permissions are not built yet. No version has been published.

## Requirements

- Android 7.0 (API level 24) or later
- Kotlin 2.3 or later in the app that installs it

The library's only runtime dependency is the Kotlin standard library: installing it adds nothing else to your app.

## Installation

Once a version is published, add it from Maven Central. In your module's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.canopy-io:canopy-android:0.1.0")
}
```

Name an exact version and move to a new one when you choose to, since a minor version may change what callers write while the SDK is below 1.0.

## How it stays in step with the API

The types the SDK reads from and sends to Canopy are generated from the same [OpenAPI documents](https://canopy-io.com/openapi) that render Canopy's API reference, and CI fails when the committed types no longer match them, so the SDK cannot silently describe an API that has moved on. The session conformance cases Canopy publishes are committed beside the tests in the same way.

## Developing

```bash
./gradlew assemble
./gradlew test
```

See [CONTRIBUTING.md](CONTRIBUTING.md) for the full set of checks, regenerating the generated files, and releasing.

## License

MIT © Canopy Identity Inc.
