# Canopy SDK for Android

Sign people in to an Android app with [Canopy](https://canopy-io.com), through Canopy's hosted login in a Custom Tab, keep their session encrypted on the device, and decide what each screen shows from the person's permissions.

## Which package

- **A native iPhone app:** the [iOS SDK](https://github.com/canopy-identity/canopy-ios), the Swift package `Canopy`.
- **A native Android app:** this package, `com.canopy-io:canopy-android`.
- **A Flutter app:** the [Flutter plugin](https://github.com/canopy-identity/canopy-flutter), `canopy_flutter`, which is built on the iOS and Android SDKs.
- **A web app:** [`@canopy-io/browser`](https://www.npmjs.com/package/@canopy-io/browser), whose README names the package for each kind of web app.

## Install

Add it from Maven Central at an exact version. In your app module's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.canopy-io:canopy-android:0.2.0")
}
```

Android 7.0 (API level 24) or later, an app compiled against API level 37 or later, and Kotlin 2.3 or later in the app that installs it. Installing it adds two libraries to your app, with what they depend on: `kotlinx-coroutines`, since the client's calls are suspend functions, and AndroidX Browser, for the Custom Tab. [`canopy/runtime-dependencies.txt`](canopy/runtime-dependencies.txt) lists every module, with its version.

### Build settings

In the same file, compile against API level 37 (it changes neither your `minSdk` nor your `targetSdk`), and name the scheme of your redirect address in the `canopyRedirectScheme` manifest placeholder:

```kotlin
android {
    compileSdk = 37

    defaultConfig {
        // The scheme of the redirect address you register: com.example.app
        // for com.example.app:/callback.
        manifestPlaceholders["canopyRedirectScheme"] = "com.example.app"
    }
}
```

The SDK's manifest, merged into your app's, declares the `INTERNET` permission and the activities that run the Custom Tab; `com.canopyio.CanopyRedirectActivity` receives every address on the `canopyRedirectScheme` scheme, and your build fails at manifest merging if the placeholder is not set. Choose a scheme that is yours alone, such as your application id, so no other app receives the answer.

### Redirecting through an App Link

To redirect through an `https` App Link instead, such as `https://app.example.com/callback`, verify your app for that host with [Digital Asset Links](https://developer.android.com/training/app-links/verify-android-applinks) and add the address to the SDK's redirect activity in your `AndroidManifest.xml`:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">
    <application>
        <activity
            android:name="com.canopyio.CanopyRedirectActivity"
            tools:node="merge">
            <intent-filter android:autoVerify="true">
                <action android:name="android.intent.action.VIEW" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.BROWSABLE" />
                <data
                    android:scheme="https"
                    android:host="app.example.com"
                    android:path="/callback" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

The `canopyRedirectScheme` placeholder must still be set: set it to your application id.

## Hosted Login

The person signs in on Canopy's hosted pages in a Custom Tab and comes back to your app. The app is a **public** OAuth client: it has a client ID and nothing else to keep, PKCE binds each sign-in to the app that started it, and the answer's `state` and the ID token's issuer, audience, nonce and expiry are checked before anything is kept. The session is kept in a file in the app's private, no-backup storage, encrypted with AES-GCM under a key held in the Android Keystore, so it is never copied to another device.

**Setup**

1. In the Developer Console, open **Access Control → Integrations → OAuth Clients** and click **Register OAuth Client**. Set **Client Type** to **Public**, give the client a **Name**, add your redirect address under **Redirect URIs** with **Add URI**, and click **Register**. Copy the **Client ID** the dialog shows; a public client has no secret.
2. Click the client's row to open its **OAuth Client Details** drawer, click **Edit client**, add your sign-out address under **Post-logout redirect URLs** with **Add URL**, and click **Save Changes**.
3. The drawer's **Credentials** show the **Issuer** to configure the app with. The SDK reads every other endpoint from its discovery document.

Each address is matched exactly. Use a private-use scheme in reverse-domain form, such as `com.example.app:/callback` and `com.example.app:/signed-out`, whose scheme is the `canopyRedirectScheme` placeholder; the scheme takes letters, digits, `+`, `-` and `.` only, so leave an underscore out of it. An `https` App Link your app declares works too ([Redirecting through an App Link](#redirecting-through-an-app-link)).

**Example**

Create one client for the app and keep it for the app's life, for example in your `Application`:

```kotlin
import com.canopyio.CanopyClient
import com.canopyio.CanopyError

val canopy = CanopyClient(
    context = this,
    issuer = "https://auth.canopy-io.com/environments/<environment_id>",
    clientId = "<public client_id>",
    redirectUri = "com.example.app:/callback",
    postLogoutRedirectUri = "com.example.app:/signed-out",
    onSessionEnd = { error ->
        // The session ended on its own: show the sign-in screen.
    },
)
```

Then, from a coroutine:

```kotlin
// At launch: read the session kept from the last run.
canopy.restoreSession()

// From your sign-in button.
try {
    canopy.signIn()
} catch (_: CanopyError.Cancelled) {
    // The person closed the Custom Tab: show the sign-in button again.
}

// From your sign-out button.
canopy.signOut()
```

Every method is safe to call from any coroutine on any thread, including the main thread: the work runs off it.

## API

**Client** (`CanopyClient`)

- `context` is any context of the app; the client keeps only the application context. `issuer` is the Environment's issuer, or your custom auth domain once one is active. `clientId` is the public client's **Client ID**. `redirectUri` and `postLogoutRedirectUri` are addresses registered on the client; without a `postLogoutRedirectUri`, the person closes Canopy's signed-out page themselves.
- `scopes` is `openid`, `profile` and `email` when left out, and each must be registered on the client. Ask for `permissions` too once the client holds it (it is added to a client's scopes through the API), so the access token can answer permission checks itself.
- `tokenStore` replaces the default `KeystoreTokenStore`, named after the issuer and the client, with a `TokenStore` of your own.
- `onSessionEnd` is called once, on a background thread, when the session ends on its own: Canopy refused a refresh (the session's lifetime ran out or it was revoked) or answered one with tokens that fail their checks. A refresh that could not finish (no answer, a server fault, a rate limit) ends nothing.

**Session**

- `restoreSession()` reads the session kept from the last run. Until it, or the first call that needs a token, has read the store, the session's status is `LOADING`.
- `signIn(options)` opens the hosted sign-in in a Custom Tab over the app, its toolbar showing the sign-in host. The tab closes by itself once the person has signed in. A sign-in replaces any session held.
- `signOut()` forgets the session, revokes its refresh token, then opens Canopy's end-session page in a Custom Tab with the ID token as the hint, so the next sign-in asks for the person again. The tab comes back to the app by itself on `postLogoutRedirectUri`. It reads the discovery document before it forgets the session: if Canopy cannot be reached before then, `signOut()` throws and the session stands. Once the session is forgotten it stays forgotten, even when a later step fails, and a sign-in or a refresh that finishes after a sign-out keeps nothing.
- `getAccessToken()` returns a current access token for your own API, or `null` when nobody is signed in. It is refreshed when a call needs one that is about to expire, not on a timer, and calls made at the same time share one refresh. A refresh that could not finish throws its error and keeps the session, so the next call tries again. `refresh()` trades the refresh token for new tokens now.
- `getSnapshot()` gives the session now: its `status` (`LOADING`, `SIGNED_IN` or `SIGNED_OUT`), the ID token's `claims` while signed in, and the `error` that ended the last sign-in or the session. `changes()` is a `Flow` that emits each time the session, a permission answer or the organizations change, so read what you render again when it does. A change made before you start collecting is not replayed, so read the snapshot once when you start.

```kotlin
canopy.changes().collect {
    val snapshot = canopy.getSnapshot()

    // snapshot.status is LOADING, SIGNED_IN or SIGNED_OUT, and
    // snapshot.claims?.email names the person who is signed in.
}

canopy.getAccessToken()?.let { token ->
    connection.setRequestProperty("Authorization", "Bearer $token")
}
```

**Claims**

- `getClaims()` reads the ID token's claims (`email`, `name`, `organizationId` and the rest), and `getAccessTokenClaims()` the access token's (`permissions`, `organizationId`, `organizationPermissions` and the rest), for display and gating only.

**Organizations**

- `listOrganizations()` returns the organizations the signed-in person belongs to, for an organization switcher: each `Organization` carries its `id`, `name` and `slug` and the person's `roles` there. It is read once and held like a check, until the token is refreshed, the organization changes or the person signs out. `getOrganizationsState()` says what is held without asking.
- To switch, sign in again with the organization's id: the Custom Tab opens again, and the answer replaces the session with one acting in that organization.

```kotlin
val organizations = canopy.listOrganizations()

// Switch to the organization the person picked.
canopy.signIn(SignInOptions(organization = organization.id))
```

**Sign-in options** (`SignInOptions`)

- `prompt = SignInOptions.Prompt.LOGIN` shows the form even when the browser holds a Canopy session.
- `prompt = SignInOptions.Prompt.NONE` shows no sign-in page: it answers at once from the browser's Canopy session, or fails with an error whose `needsSignIn` is true, as it always does when an `organization` is given too.
- `organization` signs straight into an organization, by its id. `loginHint` is an email address to put in the form. `uiLocales` is the languages to show the hosted pages in, most preferred first (`"es fr"`).

```kotlin
canopy.signIn(SignInOptions(prompt = SignInOptions.Prompt.LOGIN))
```

## Permissions

```kotlin
val canEdit = canopy.checkPermission("projects.edit", nodeId = project.nodeId)

// What is held now, without asking.
val state = canopy.getPermissionState("projects.edit", nodeId = project.nodeId)
```

- `checkPermission(permission, nodeId)` answers whether the signed-in person holds a permission at a node, walking its ancestors, or anywhere in the Environment without a node. `checkPermissions(checks)` asks several at once and answers in their order. With nobody signed in the answer is `false`.
- `getPermissionState(permission, nodeId)` says what is known without asking: `Loading`, `Allowed`, `Denied` or `Error`. Show a gated control only on `Allowed`. It is a suspend function too, so a composable calls it from `produceState`.
- `listPermissions()` lists every key the person holds anywhere.

**How the checks are sent.** The access token answers what it can at once, with no request: with the `permissions` scope it carries what the person holds anywhere and, in a session inside an organization, what they hold at that organization. The rest go to Canopy's API, and the checks asked within 8 milliseconds of the first, from any coroutine, go together, up to 100 checks a request, so the composables of a screen, each asking from its own `LaunchedEffect` or `produceState`, share one. Each answer is held until the access token is refreshed, the organization changes or the person signs out, a check already held or on its way is never sent again, and nothing is asked again on a timer. A failed check is held for 30 seconds, or longer when the answer's `Retry-After` asks for longer, so a screen that recomposes cannot turn an outage into a stream of requests.

**A lazy list asks for its rows in one call.** A `LazyColumn` composes its rows as they scroll into view, on different frames, so rows that each ask for themselves fall outside one window and can send a request each. When the list's data arrives, ask for every row with one `checkPermissions` call, and let each row read its answer with `getPermissionState`, which asks nothing.

```kotlin
import com.canopyio.PermissionCheck

val answers = canopy.checkPermissions(
    projects.map { PermissionCheck("projects.edit", nodeId = it.nodeId) },
)
```

These checks decide what a screen shows. Your API still verifies the access token and authorizes every request it receives.

## Errors

A failure is a `CanopyError`, carrying the same error codes as Canopy's other SDKs, with one exception: a stored session that cannot be read throws the store's own error. Branch on `code`, never on a message.

- `CanopyError.Refused`: Canopy answered and refused, or the client refused what it was handed. `code` is an OAuth error (`invalid_grant`, `login_required`), the API's error code (`request.rate_limited`), or the client's own (`state_mismatch`, `invalid_token`, `invalid_issuer`, `server_error`, `session_changed`). `status` and `retryAfterSeconds` come from the response, and `needsSignIn` is true when the person has to sign in through the hosted pages: show your sign-in button rather than trying again silently.
- `CanopyError.Unreachable`: no answer could be read from Canopy, or no browser could open the Custom Tab.
- `CanopyError.Cancelled`: the person closed the Custom Tab without finishing. Nothing changed.
- `CanopyError.UnsupportedRedirectUri`: the redirect or sign-out address cannot receive an answer on Android, such as an `http` address.

## Learn more

- [Native & Mobile Apps](https://canopy-io.com/docs/authentication/native-apps)
- [Android SDK](https://canopy-io.com/docs/sdks-and-libraries/android)
- [Changelog](./CHANGELOG.md)

## Contributing

```bash
./gradlew assemble
./gradlew test
```

The build needs a JDK 17 or later and the Android SDK with the Android 37 platform installed. [CONTRIBUTING.md](CONTRIBUTING.md) has the full set of checks, regenerating the generated files, and releasing.

**How it stays in step with the API.** The types the SDK reads from and sends to Canopy are generated from the same [OpenAPI documents](https://canopy-io.com/openapi) that render Canopy's API reference, and CI fails when the committed types no longer match them. The session conformance cases Canopy publishes are committed beside the tests the same way, and the tests replay each one through `CanopyClient`.

## License

MIT © Canopy IO
