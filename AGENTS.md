# AGENTS.md

Guidance for AI coding agents.

## Working in this repository

- One Gradle build with three modules: `canopy`, the Android library published
  to Maven Central; `canopy-ui`, the Embedded Sign-In Form and the Embedded
  Account Form in Jetpack Compose, published beside it at the same version, with its own allowlist
  (`canopy-ui/runtime-dependencies.txt`); and `tools`, the code generator,
  which is never published. `canopy` never depends on `canopy-ui` or Compose.
  `CONTRIBUTING.md` covers the checks, the generated files and releasing. Run
  every check it lists before calling a change done.
- The library's runtime dependencies must match `canopy/runtime-dependencies.txt`
  exactly; CI fails if one appears that is not listed. The SDK declares four
  dependencies, `kotlinx-coroutines`, AndroidX Browser, and AndroidX Credential
  Manager with its Google Play services artifact (the passkey prompts); the
  rest of the list is what they and Kotlin require. Never add a dependency, or change the list,
  without asking. Prefer what Android and the Kotlin standard library ship
  (`org.json`, `HttpURLConnection`, `kotlin.io.encoding.Base64`, the Android
  Keystore) to a library.
- The public API is small on purpose: `CanopyClient`, `CanopyDirectClient` and
  the types their calls take and return. Everything else is `internal`, with explicit API mode on;
  every public declaration has KDoc.
- Tests are JVM unit tests under `canopy/src/test` and `canopy-ui/src/test`,
  never instrumented or Robolectric. `FormReplayTest` plays the Direct API
  conformance cases through the sign-in form's model, and `AccountReplayTest`
  the ones the account form makes through its model. The HTTP transport, the clock, the Custom Tab launcher, the
  passkey prompt and the Keystore key sit behind internal interfaces so tests
  replace them.
  `SessionConformanceReplayTest` replays every session conformance case
  through the real `CanopyClient`, and `DirectConformanceReplayTest` every
  Direct API case through the real `CanopyDirectClient`; a case needing a
  capability the client lacks is reported as skipped, and a capability the
  replay does not know fails. `SessionLayerTest` runs the same session steps
  against both clients.
- `canopy/src/main/kotlin/com/canopyio/generated/`,
  `canopy/src/test/resources/session-conformance.json` and
  `canopy/src/test/resources/direct-conformance.json` are generated from what
  Canopy publishes; never edit them by hand (`./gradlew :tools:generate`). The
  generator is the `tools` module, driven by `tools/sources.json`. Internal
  generated types are in package `com.canopyio.generated`; public ones are in
  package `com.canopyio`, in their own file in the same directory.
- Formatting is ktfmt (Kotlin style) through Spotless; CI runs
  `./gradlew spotlessCheck`, and `./gradlew spotlessApply` fixes it.
- Every version is pinned exactly in `gradle/libs.versions.toml` and the Gradle
  wrapper; never use a range, `latest` or `+`.
- Every change that reaches an app installing the SDK adds an entry under
  "Unreleased" in `CHANGELOG.md`.
- `CanopySdk.VERSION` is the released version and the version published to
  Maven Central; it changes only when a release is prepared, and the release
  workflow refuses a tag that differs from it.
