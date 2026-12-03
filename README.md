# Canopy SDK for Android

The official Kotlin client library for [Canopy](https://canopy-io.com), hierarchical identity and access management for B2B SaaS.

## Status

In development, and not yet ready for production use. Versions stay below 1.0 while the SDK takes shape, and a minor version may change what callers write.

## What it does

`CanopyClient` signs a person in to your app through Canopy's hosted login and holds their session:

- **Sign-in** opens the hosted pages in a Custom Tab as a public OAuth client with PKCE: no client secret ships in the app. It checks the answer's `state` and the ID token's issuer, audience, nonce and expiry before keeping anything. The redirect address is a private-use scheme (`com.example.app:/callback`) or an `https` App Link your app is verified for.
- **The session** is kept in a file in the app's private, no-backup storage, encrypted with AES-GCM under a key held in the Android Keystore, so it is never copied to another device. The access token is refreshed when it is within 60 seconds of expiring, calls made at the same time share one refresh, and the session ends on its own only when Canopy refuses a refresh; `onSessionEnd` tells you when it does.
- **Sign-out** forgets the session, revokes its refresh token, and ends the person's Canopy session in a Custom Tab, so the next sign-in asks for them again. A sign-out is never undone by a sign-in or a refresh that finishes after it.
- **Permission checks** answer whether the person holds a permission, at a node or anywhere, from the access token when it can say and otherwise from Canopy's API, with the checks a screen asks for gathered into one request: every check asked within 8 milliseconds of the first, from any coroutine, goes together. A failed check is kept for 30 seconds, or as long as the answer's `Retry-After` says, so a screen that recomposes cannot turn an outage into a stream of requests. Checks decide what a screen shows; your API still authorizes every request.
- **Organizations** lists the organizations the person belongs to, for a switcher; signing in again with one switches to it.

## Requirements

- Android 7.0 (API level 24) or later
- Kotlin 2.3 or later in the app that installs it

Installing the SDK adds two libraries to your app, with what they depend on: `kotlinx-coroutines` (the client's calls are suspend functions) and AndroidX Browser (the Custom Tab). [`canopy/runtime-dependencies.txt`](canopy/runtime-dependencies.txt) lists every module, with its version.

## Installation

Add it from Maven Central, and name the scheme of your redirect address. In your app module's `build.gradle.kts`:

```kotlin
android {
    defaultConfig {
        // The scheme of the redirect address you register: com.example.app
        // for com.example.app:/callback.
        manifestPlaceholders["canopyRedirectScheme"] = "com.example.app"
    }
}

dependencies {
    implementation("com.canopy-io:canopy-android:0.2.0")
}
```

Name an exact version and move to a new one when you choose to, since a minor version may change what callers write while the SDK is below 1.0.

The SDK's manifest, merged into your app's, declares the `INTERNET` permission and the activities that run the Custom Tab; one of them, `com.canopyio.CanopyRedirectActivity`, receives every address on the `canopyRedirectScheme` scheme. Your build fails at manifest merging if the placeholder is not set. Choose a scheme that is yours alone, such as your application id, so no other app receives the answer.

### Redirecting through an App Link

To use an `https` redirect address instead, such as `https://app.example.com/callback`, verify your app for that host ([Digital Asset Links](https://developer.android.com/training/app-links/verify-android-applinks)) and add the address to the SDK's redirect activity in your `AndroidManifest.xml`:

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

The `canopyRedirectScheme` placeholder must still be set; set it to your application id.

## Usage

Register a public OAuth client in the Developer Console with your redirect address, then create one client for the app, for example in your `Application`:

```kotlin
import com.canopyio.CanopyClient
import com.canopyio.CanopyError

val canopy = CanopyClient(
    context = this,
    issuer = "https://<your auth domain>/environments/<environment-id>",
    clientId = "<client-id>",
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

// Sign in. Throws CanopyError.Cancelled if the person closes the Custom Tab.
try {
    canopy.signIn()
} catch (_: CanopyError.Cancelled) {
    // Show the sign-in button again.
}

// Call your API with a current access token; null when nobody is signed in.
canopy.getAccessToken()?.let { token ->
    connection.setRequestProperty("Authorization", "Bearer $token")
}

// Decide what to show.
val canEdit = canopy.checkPermission("projects.edit", nodeId = "<node-id>")

// Re-render when the session or an answer changes. A change made before you
// start collecting is not replayed, so read the snapshot once when you start.
canopy.changes().collect {
    val snapshot = canopy.getSnapshot()
}

canopy.signOut()
```

In Compose, each composable can check from its own `LaunchedEffect` or `produceState`: the checks one screen asks for within 8 milliseconds leave in one request. `getPermissionState` and `getOrganizationsState` answer at once from what is held, for rendering between `changes()` emissions.

## Errors

Every failure is a `CanopyError`, carrying the same error codes as Canopy's other SDKs:

- `CanopyError.Refused`: Canopy answered and refused, or the client refused what it was handed. Branch on `code`: an OAuth `error` (`invalid_grant`, `login_required`), the API's `error.code` (`request.rate_limited`), or the client's own (`state_mismatch`, `invalid_token`, `invalid_issuer`, `server_error`, `session_changed`). `status` and `retryAfterSeconds` come from the response. `needsSignIn` is true when the person has to sign in through the hosted pages.
- `CanopyError.Unreachable`: no answer could be read.
- `CanopyError.Cancelled`: the person closed the Custom Tab without finishing. Nothing changed.
- `CanopyError.UnsupportedRedirectUri`: the redirect or post-logout address cannot receive an answer on Android (an `http` address, for example).

## How it stays in step with the API

The types the SDK reads from and sends to Canopy are generated from the same [OpenAPI documents](https://canopy-io.com/openapi) that render Canopy's API reference, and CI fails when the committed types no longer match them, so the SDK cannot silently describe an API that has moved on. The session conformance cases Canopy publishes are committed beside the tests in the same way, and the tests replay each one through `CanopyClient`.

## Developing

```bash
./gradlew assemble
./gradlew test
```

See [CONTRIBUTING.md](CONTRIBUTING.md) for the full set of checks, regenerating the generated files, and releasing.

## License

MIT © Canopy Identity Inc.
