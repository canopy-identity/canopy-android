# AGENTS.md

Guidance for AI coding agents.

## Working in this repository

- One Gradle build with two modules: `canopy`, the Android library published to
  Maven Central, and `tools`, the code generator, which is never published.
  `CONTRIBUTING.md` covers the checks, the generated files and releasing. Run
  every check it lists before calling a change done.
- The library's runtime dependencies must match `canopy/runtime-dependencies.txt`
  exactly; CI fails if one appears that is not listed. Today the list holds only
  what Kotlin itself requires. Never add a dependency, or change the list,
  without asking. Prefer what Android and the Kotlin standard library ship
  (`org.json`, `kotlin.io.encoding.Base64`) to a library.
- `canopy/src/main/kotlin/com/canopyio/generated/` and
  `canopy/src/test/resources/session-conformance.json` are generated from what
  Canopy publishes; never edit them by hand (`./gradlew :tools:generate`). The
  generator is the `tools` module, driven by `tools/sources.json`.
- Formatting is ktfmt (Kotlin style) through Spotless; CI runs
  `./gradlew spotlessCheck`, and `./gradlew spotlessApply` fixes it.
- Every version is pinned exactly in `gradle/libs.versions.toml` and the Gradle
  wrapper; never use a range, `latest` or `+`.
- Every change that reaches an app installing the SDK adds an entry under
  "Unreleased" in `CHANGELOG.md`.
- `CanopySdk.VERSION` is the released version and the version published to
  Maven Central; it changes only when a release is prepared, and the release
  workflow refuses a tag that differs from it.
