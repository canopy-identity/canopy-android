# Contributing

Run every check before every push, not the pieces: CI runs the same steps in
the same order (`.github/workflows/ci.yml`), and skipping one locally is how a
pull request goes red on the first run.

```bash
./gradlew spotlessCheck
./gradlew assemble
./gradlew test
./gradlew :canopy:lintRelease :canopy-ui:lintRelease
./gradlew :tools:generate --args=--check
./gradlew :canopy:checkRuntimeDependencies :canopy-ui:checkRuntimeDependencies
./gradlew :canopy:generatePomFileForMavenPublication :canopy-ui:generatePomFileForMavenPublication
```

The build needs a JDK 17 or later (`JAVA_HOME`; the one bundled with Android
Studio works) and the Android SDK (`ANDROID_HOME`, or `sdk.dir` in a
`local.properties` file, which git ignores) with the Android 36 platform
installed. Gradle itself comes from the committed wrapper.

`./gradlew spotlessApply` fixes what `spotlessCheck` reports. The formatter is
ktfmt in its Kotlin style, for every Kotlin source and build script.

Lint fails on any warning: a library's warnings become every app's warnings.

CI adds two checks the commands above do not: it reads each generated POM and
fails if it lacks any element Maven Central requires (coordinates, name,
description, URL, licence, developers, SCM), and it fails if the SDK's
allowlist names a Compose module.

## Modules

- `canopy`: the SDK, published as `com.canopy-io:canopy-android`.
- `canopy-ui`: the Embedded Sign-In Form (`CanopySignIn`) and the Embedded
  Account Form (`CanopyAccount`), drawn with Jetpack Compose, published
  as `com.canopy-io:canopy-android-ui` at the SDK's version. It depends on
  `canopy`; `canopy` never depends on it, so an app that signs in through the
  hosted login alone never resolves Compose.
- `tools`: the generator, never published.

The forms' unit tests run on the JVM and replay the Direct API conformance
cases through their models (`FormReplayTest` for signing in,
`AccountReplayTest` for the account form), compiling the SDK's replay support
(`canopy/src/test/kotlin/com/canopyio/support`) beside them. The debug variant
holds a catalog of every state both forms draw, `CanopySignInCatalog`, the
account form's states in the `account-*` groups after the sign-in ones, which
the published release variant leaves out.

**The screen snapshots.** `ScreenSnapshotTest` draws every state the catalog
lists with the real views, on the JVM with Robolectric's native graphics and
the platform's own fonts, captured by Roborazzi, on a phone 375 dp wide at
twice its density, portrait, as tall as the state's content where that runs
past 667 dp. It draws each state five ways (`ScreenSnapshots.Variant`) and
compares each with its approved image, pixel by pixel:

- `light` and `dark`;
- `largest-text`: light at a font scale of 2.0, the largest Android offers;
- `rtl`: light, with both forms' wording set right to left;
- `brand`: light, in a customized Environment's look, the theme and logo in
  the snapshots repository's `fixtures` folder.

`./gradlew test` leaves the snapshot tests out: they run only through the
script, which sets the mode. The approved images live in their own repository,
[canopy-mobile-snapshots](https://github.com/canopy-identity/canopy-mobile-snapshots),
under `android/<variant>/<group>/<state>.png`, and `canopy-ui/snapshots/pin`
names the commit of it this repository is checked against. The check is run by
hand:

```bash
canopy-ui/snapshots/snapshots.sh check
```

A state that differs, a state with no approved image and an approved image of
no state each fail the check, which lists them all; the drawn image, the
approved one and their difference are written to
`canopy-ui/build/snapshots/failures`, in the same `<variant>/<group>/` layout.

To accept a changed image, or a new state's:

1. Draw every state into a checkout of the snapshots repository:
   `canopy-ui/snapshots/snapshots.sh record <path to canopy-mobile-snapshots>`.
   It replaces the `android` folder, so a removed state's images go with it.
2. Open a pull request there with the changed images.
3. Set `canopy-ui/snapshots/pin` to that commit in the same pull request here.

`CANOPY_SNAPSHOTS_REFERENCE=<path> canopy-ui/snapshots/snapshots.sh check`
checks against a local checkout instead of the pinned commit. When the approved
images were drawn with other versions of Robolectric or Roborazzi
(`android/rendered-with.txt`), `check` says so: text and controls can differ
between them, so check and record with the versions that file names.

## Dependencies

Every module an app inherits by installing the SDK (the release variant's
runtime classpath, transitive dependencies included) must be listed, with its
version, in `canopy/runtime-dependencies.txt`, and
`./gradlew :canopy:checkRuntimeDependencies` fails when the two differ in
either direction. The form has its own list, `canopy-ui/runtime-dependencies.txt`,
checked by `./gradlew :canopy-ui:checkRuntimeDependencies` the same way. The SDK declares four dependencies of its own:
`kotlinx-coroutines`, because the client's calls are suspend functions and its
change notifications a `Flow`; AndroidX Browser, for the Custom Tab; and
AndroidX Credential Manager with its Google Play services artifact, for the
passkey and security key prompts, which the Play services artifact runs below
Android 14, where the platform has no Credential Manager. The rest of the list
is what those four and Kotlin require.

The form declares four of its own beside the SDK: Compose UI, for the
runtime, `ComposeView`, text and graphics; Compose Foundation, for its text
fields, scrolling and pressable rows; Lifecycle's ViewModel with
SavedStateHandle, which keep its place through a rotation and the process
being ended; and Activity, whose back dispatcher lets the system's back run a
screen's way back, at the version the SDK and Compose already resolve. The
rest of its list is what those four require.

Anything the SDK depends on is resolved into every app that installs it, so a
dependency is added on purpose, with the allowlist changed in the same pull
request, or not at all. Prefer what Android and the Kotlin standard library
ship: `org.json` for JSON, `kotlin.io.encoding.Base64`, the Android Keystore.
(`java.util.Base64` needs API level 26, above the SDK's minimum.) Test-only
dependencies (`testImplementation`) are not published and are not on the list.

## Branches

Feature pull requests go into `development`. A release is a pull request from
`development` into `main`, merged with a merge commit, never a squash.

## Generated files

Two kinds of file are generated from what Canopy publishes, and never edited by
hand:

- `canopy/src/main/kotlin/com/canopyio/generated/*.kt`: Kotlin data classes
  for the OpenAPI schemas listed in `tools/sources.json`, one file per OpenAPI
  document, each with a `fromJson` and a `toJson` over `org.json`, which
  Android ships, so they add no dependency. A class is internal unless its
  source's `public` map names its schema, or a public schema refers to it: a
  public class takes the name the map gives it (a key ending in `*` renames
  every public schema starting with it), with public properties and KDoc, but
  an internal constructor, `fromJson` and `toJson`, so only the SDK makes and
  reads one. Internal classes are declared in package
  `com.canopyio.generated`; public ones in package `com.canopyio`, beside the
  hand-written types, in a second file the source names as `public_output`
  (`PortalPublicSchemas.kt`), which stays in the `generated` directory. The
  generator stops when a public name would hold `Dto`, when two schemas would
  share a name, and when a public name is one a hand-written file in
  `com.canopyio` already declares. A string `enum` in a schema becomes
  an inline value class over `String` with one constant per value the document
  names, never a Kotlin `enum class`: an enum class cannot hold a value it does
  not list, so a value the API adds would break reading in apps already
  shipped. The value class reads any value, and writes it back unchanged.
- `canopy/src/test/resources/session-conformance.json`: the session conformance
  cases, what a client signing a person in through Canopy's hosted login must
  do. `SessionConformanceReplayTest` replays each case through the real
  `CanopyClient`, and reports a case that needs a browser page
  (`page_redirect`, `silent_resume`) as skipped.
- `canopy/src/test/resources/direct-conformance.json`: the Direct API
  conformance cases, what a client signing a person in from its own form must
  send and keep. `DirectConformanceReplayTest` replays each case through the
  real `CanopyDirectClient`, which declares the capabilities
  `body_refresh_token`, `native_form` and `passkey`, and reports a case that
  needs a capability it lacks (`cookie_session`, `web_form`) as skipped,
  naming it. A passkey case scripts the system prompt's answer, so the replay
  never reaches Credential Manager.

```bash
./gradlew :tools:generate                  # write them
./gradlew :tools:generate --args=--check   # fail if a committed one is stale
```

The generator is its own module, `tools`, which is never published, so an app
that installs the SDK never resolves it. It handles only the schema constructs
the listed schemas use, and stops with the schema and the keyword it does not
handle rather than emit a type that reads something else. To generate another
schema, add its name to `tools/sources.json` with every schema it refers to.
It formats what it writes with the same ktfmt as `spotlessCheck`.

`--check` fails when a committed file no longer matches what Canopy publishes.
When a source cannot be reached (no network, or a 404 because Canopy has not
published it yet) it prints a `SKIPPED` line and exits 0: unreachable is a
missing precondition, not a sign that the API changed.

### Generating against an unreleased API

Each source is read from its published URL by default. Point one elsewhere,
at a URL or a file path, with its override:

| Source                           | Override                         |
| -------------------------------- | -------------------------------- |
| The OAuth OpenAPI document       | `CANOPY_OAUTH_SPEC_URL`          |
| The portal OpenAPI document      | `CANOPY_PORTAL_SPEC_URL`         |
| The session conformance cases    | `CANOPY_SESSION_CONFORMANCE_URL` |
| The Direct API conformance cases | `CANOPY_DIRECT_CONFORMANCE_URL`  |

```bash
CANOPY_PORTAL_SPEC_URL="$HOME/Development/canopy/apps/canopy-api/spec/openapi.portal.json" \
  ./gradlew :tools:generate
```

A generated Kotlin file's header names the published URL whatever it was read
from, so generating from a local copy and checking against the URL compare the
content alone.

### Which address CI checks against

CI sets all four overrides to the address that matches the branch:

- A pull request into `development`, and a push to it, read
  `https://staging.canopy-io.com`, which Canopy publishes from its own
  `development` branch on every merge. A change that follows an API change can
  merge here before Canopy releases it.
- Everything else, a pull request into `main` and the release included, reads
  `https://canopy-io.com`. An SDK is released only once production serves what
  it was generated from.

To run the staging check locally, set each override to the same path under
`https://staging.canopy-io.com`, for example
`CANOPY_PORTAL_SPEC_URL=https://staging.canopy-io.com/openapi/portal.json ./gradlew :tools:generate --args=--check`.

## After a Canopy deploy

A Canopy deploy that changes what this SDK reads makes the committed files
stale, and nothing in either repository says so on its own. Two things cover
that gap.

- The **Spec drift** workflow (`.github/workflows/spec-drift.yml`) runs every
  Monday against `development` and opens an issue labelled `spec-drift` when a
  generated file has moved. Run it by hand from the Actions tab right after a
  deploy rather than waiting for the schedule. A run that could not reach a
  source shows a warning, not a failure.
- **Regenerating is a normal pull request.** On a branch off `development`,
  run the generator and read the diff of the generated files: it is the record
  of what changed. Add an entry under "Unreleased" in `CHANGELOG.md` when the
  change reaches callers, run the checks, and open the pull request into
  `development`.

## Releasing

The SDK is published to Maven Central as `com.canopy-io:canopy-android`, and
the form as `com.canopy-io:canopy-android-ui`, both under the same version (the
group and artifacts are set once, in `gradle.properties`). The release
publishes the SDK first, then the form. A version is a plain
`MAJOR.MINOR.PATCH` with no `v` prefix, the same string for the tag, the
GitHub Release and the Maven Central version, and stays below 1.0 until the
SDK is declared stable.

1. **Every pull request that changes what an app sees adds an entry under
   "Unreleased" in `CHANGELOG.md`.** Write it for someone deciding whether to
   take the version: what they gain, and whether anything they write changes.
2. **Prepare the release on a branch off `development`.** Set
   `CanopySdk.VERSION` in `canopy/src/main/kotlin/com/canopyio/CanopySdk.kt` to
   the new version (a patch when additive, a minor when a caller's code must
   change), and rename the "Unreleased" heading to `## [X.Y.Z] - YYYY-MM-DD`
   with a new empty "Unreleased" above it. The build reads the published
   version from that line, so there is no second place to change. Merge it
   into `development`.
3. **Open a `release:` pull request from `development` into `main` and merge
   it with a merge commit.**
4. **Walk the sandbox on the candidate before tagging.** In the `canopy`
   repository, Claude walks `runbooks/journeys/android_sandbox_test.md` Parts 0 to
   13 ("Agent walk" in that file says how), with the sandbox built against a checkout of the merge commit on `main` (its Part 0 says how),
   and records the result with its screenshots on the release's OPS ticket.
   A failure is fixed by pull request and the walk repeated. Nothing is
   tagged until the walk passes: it is the only check that runs this SDK on
   a device.
5. **Tag the merge commit on `main` and push the tag:**

   ```bash
   git fetch origin
   git tag X.Y.Z origin/main
   git push origin X.Y.Z
   ```

The **Release** workflow (`.github/workflows/release.yml`) then runs every CI
check on the tagged commit, refuses the tag unless it is on `main`, equals
`CanopySdk.VERSION` and has a non-empty section in `CHANGELOG.md`, signs and
publishes the library to Maven Central through the Central Portal, waits until
Central reports it published, and creates a GitHub Release whose notes are
that section.

Publishing to Maven Central is the irreversible step: once a version is
published it can never be replaced or deleted, by anyone, and apps resolve it
from then on. A mistake in a published version is fixed only by publishing the
next one. Everything that can refuse a release therefore runs before the
publish step, and none of it can be skipped.

The repository's **Protect version tags** ruleset refuses to move or delete a
version tag, for everyone, so a tag always names the commit its version was
published from.

If the workflow refuses a tag before publishing, nothing was published, but
the tag is still there. A repository owner turns the **Protect version tags**
ruleset off (Settings, Rules, Rulesets), deletes the tag
(`git push origin :refs/tags/X.Y.Z` and `git tag -d X.Y.Z`), and turns the
ruleset back on. Then fix the cause on `main` by pull request and tag again.

If it failed after publishing, re-run it from the Actions tab: a version
already on Maven Central is not published again, and an existing GitHub
Release is left as it is. Central can take a while to show a new version at
`repo1.maven.org`; a re-run within that window tries to publish again and
Central refuses the duplicate, so wait and re-run.

The **Protect main and development** ruleset refuses to delete or force-push
either branch.

### What the release workflow needs

The publish job runs in the GitHub environment `maven-central`, which admits
only version tags and holds its four secrets. Never write their values anywhere
else.

| Secret                   | What it is                                                            |
| ------------------------ | --------------------------------------------------------------------- |
| `MAVEN_CENTRAL_USERNAME` | The username of a Central Portal user token (not the account's login) |
| `MAVEN_CENTRAL_PASSWORD` | The password of that user token                                       |
| `SIGNING_KEY`            | The ASCII-armored PGP secret key that signs every published file      |
| `SIGNING_KEY_PASSWORD`   | That key's passphrase                                                 |

The signing key is `Canopy IO <security@canopy-io.com>` (RSA 4096). Its public
half is on `keyserver.ubuntu.com`, where Central looks it up to check the
signatures. It expires on December 2, 2028; extending it means publishing the
public half again and replacing `SIGNING_KEY`.

The owner keeps a copy of each value in the 1Password vault **Canopy
Production**: `MAVEN_CENTRAL_TOKEN (canopy-android)`,
`SIGNING_KEY (canopy-android)` and `SIGNING_KEY_PASSWORD (canopy-android)`.

### Checking a publication locally

Every published file is signed, so a local publish needs a key too. A
throwaway one shows the whole layout without touching Maven Central:

```bash
gpg --quick-generate-key "Local dry run <dry-run@example.invalid>" rsa3072 sign never
export ORG_GRADLE_PROJECT_signingInMemoryKey="$(gpg --export-secret-keys --armor dry-run@example.invalid)"
export ORG_GRADLE_PROJECT_signingInMemoryKeyPassword="<the passphrase you chose>"
./gradlew publishToMavenLocal -Dmaven.repo.local="$PWD/build/maven-dry-run"
```

`build/maven-dry-run/com/canopy-io/canopy-android/X.Y.Z/` (and
`canopy-android-ui/X.Y.Z/` beside it) then holds the AAR,
the sources and javadoc jars, the POM and the Gradle module file, each with its
`.asc` signature: what Central receives.

### After a release

- The Releases page shows the version, with its changelog section as the body.
- `https://central.sonatype.com/artifact/com.canopy-io/canopy-android` and
  `https://central.sonatype.com/artifact/com.canopy-io/canopy-android-ui` list
  the version, and a new app resolves both from Maven Central.
