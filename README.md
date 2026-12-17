# Canopy SDK for Android

Sign people in to an Android app with [Canopy](https://canopy-io.com), through Canopy's hosted login in a Custom Tab or a form your app draws itself, keep their session encrypted on the device, and decide what each screen shows from the person's permissions.

## Which package

- **A native iPhone app:** the [iOS SDK](https://github.com/canopy-identity/canopy-ios), the Swift package `Canopy`.
- **A native Android app:** this package, `com.canopy-io:canopy-android`.
- **A Flutter app:** the [Flutter plugin](https://github.com/canopy-identity/canopy-flutter), `canopy_flutter`, which is built on the iOS and Android SDKs.
- **A web app:** [`@canopy-io/browser`](https://www.npmjs.com/package/@canopy-io/browser), whose README names the package for each kind of web app.

## Install

Add it from Maven Central at an exact version. In your app module's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.canopy-io:canopy-android:0.4.0")
}
```

For the [sign-in form](#sign-in-form) drawn in Jetpack Compose, add its library beside the SDK, at the same version:

```kotlin
dependencies {
    implementation("com.canopy-io:canopy-android:0.4.0")
    implementation("com.canopy-io:canopy-android-ui:0.4.0")
}
```

Android 7.0 (API level 24) or later, an app compiled against API level 36 or later, and Kotlin 2.3 or later in the app that installs it. Installing it adds four libraries to your app, with what they depend on: `kotlinx-coroutines`, since the client's calls are suspend functions, AndroidX Browser, for the Custom Tab, and AndroidX Credential Manager with its Google Play services artifact, for the passkey and security key prompts of `CanopyDirectClient`. [`canopy/runtime-dependencies.txt`](canopy/runtime-dependencies.txt) lists every module, with its version.

### Build settings

In the same file, compile against API level 36 or later (it changes neither your `minSdk` nor your `targetSdk`), and name the scheme of your redirect address in the `canopyRedirectScheme` manifest placeholder:

```kotlin
android {
    compileSdk = 36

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

**The process being ended**

Android may end the app's process while the Custom Tab is open. The sign-in is kept until the tab answers, encrypted like the session, so when the person finishes signing in the redirect starts the app again, closes the tab, and the client made in the new process finishes the sign-in. Nobody is waiting for `signIn()` then: render from `getSnapshot()` each time `changes()` emits, and the person appears signed in.

## API

**Client** (`CanopyClient`)

- `context` is any context of the app; the client keeps only the application context. `issuer` is the Environment's issuer, or your custom auth domain once one is active. `clientId` is the public client's **Client ID**. `redirectUri` and `postLogoutRedirectUri` are addresses registered on the client; without a `postLogoutRedirectUri`, the person closes Canopy's signed-out page themselves.
- `scopes` is `openid`, `profile` and `email` when left out, and each must be registered on the client. Ask for `permissions` too once the client holds it (it is added to a client's scopes through the API), so the access token can answer permission checks itself.
- `tokenStore` replaces the default `KeystoreTokenStore`, named after the issuer and the client, with a `TokenStore` of your own.
- `onSessionEnd` is called once, on a background thread, when the session ends on its own: Canopy refused a refresh (the session's lifetime ran out or it was revoked) or answered one with tokens that fail their checks. A refresh that could not finish (no answer, a server fault, a rate limit) ends nothing.

**Session**

- `restoreSession()` reads the session kept from the last run. Until it, or the first call that needs a token, has read the store, the session's status is `LOADING`.
- `signIn(options)` opens the hosted sign-in in a Custom Tab over the app, its toolbar showing the sign-in host. The tab closes by itself once the person has signed in. A sign-in replaces any session held.
- `signOut()` forgets the session, revokes its refresh token, then opens Canopy's end-session page in a Custom Tab with the ID token as the hint, so the next sign-in asks for the person again. The tab comes back to the app by itself on `postLogoutRedirectUri`. The session is forgotten first, so the person is signed out of the app even with no network, and even when the stored session cannot be read. Ending the session in the tab revokes the tokens too, so the tab opens even when the revocation gets no answer. `signOut()` throws `Unreachable` when Canopy's discovery document could not be read, or when the revocation got no answer and the tab was closed before it came back on `postLogoutRedirectUri`. Without a post-logout address closing the tab is how it ends, so the app cannot be told whether Canopy was reached. Once the session is forgotten it stays forgotten, even when a later step fails, and a sign-in or a refresh that finishes after a sign-out keeps nothing, its refresh token revoked. When the store cannot delete the session, `KeystoreTokenStore` empties its file, which then reads as no session, and `signOut()` throws the store's `IOException` once every other step is done.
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

## Direct API

When the app must draw its own sign-in form, `CanopyDirectClient` signs the person in through Canopy's Direct API instead: the app sends what the person types, and Canopy answers each step. The app then handles the password itself, and offers only the sign-in methods its own form builds. Its session is the same as `CanopyClient`'s: the refresh token is kept in the app's private, no-backup storage, encrypted with AES-GCM under a key held in the Android Keystore, the access token is refreshed when a call needs one that is about to expire, and the permission and organization calls below answer the same way.

**Setup**

1. In the Developer Console, open **Access Control → Integrations → Publishable Keys** and click **Create Key**. Name the key, choose **Native** as its type, and confirm. A native key receives the refresh token in the response body, which the SDK keeps. The key is not a secret.
2. For single sign-on, social sign-in or linking a social account, add your return address to the Environment's SSO return URLs, such as `com.example.app:/sso`, whose scheme is the `canopyRedirectScheme` placeholder.

**Example**

Create one client for the app and keep it:

```kotlin
import com.canopyio.CanopyDirectClient
import com.canopyio.DirectSignInResult
import com.canopyio.MfaCodeFactor
import com.canopyio.SignInStep

val canopy = CanopyDirectClient(
    context = this,
    publishableKey = "pk_…",
    baseUrl = "https://auth.canopy-io.com",
    onSessionEnd = { error ->
        // The session ended on its own: show the sign-in screen.
    },
)
```

Then, from a coroutine:

```kotlin
// At launch: trade the refresh token kept from the last run.
canopy.start()

// From your sign-in form.
when (val step = canopy.signInWithPassword(email, password)) {
    is SignInStep.SignedIn -> showHome(step.identity)
    is SignInStep.MfaRequired -> askForCode(step.challengeToken, step.factors)
    is SignInStep.MfaEnrollmentRequired -> showEnrollment(step)
    is SignInStep.ProfileCompletionRequired -> askFor(step.fields)
    is SignInStep.VerifyEmail -> showCheckYourEmail(step.email)
}

// Answering the second factor.
canopy.verifyMfaCode(challengeToken, MfaCodeFactor.TOTP, code, rememberDevice = true)
```

**Starting**

- `start(url)` restores the session at launch: the kept refresh token is traded once, and the result is a signed-in `DirectSignInResult.Step`, or `DirectSignInResult.SignedOut` when nothing was kept or Canopy refused it. Given the address a single sign-on, social sign-in or link came back to, it checks that address's `state` against the one kept when the person left and finishes it. A refusal, or a `state` this client did not keep (`state_mismatch`), is `DirectSignInResult.Error`, not a thrown error.
- `getConfig()` reads the Environment's sign-in methods, branding, sign-up fields and languages. `getText(language, form)` reads the form's words in a language, and `getTheme()` its look as values (colors, fonts, sizes, the logo), for drawing it with your own views. Both are held with their `ETag` and asked for again with it.
- `solveCaptcha()` answers the Environment's CAPTCHA on the device, when the configuration's `requireCaptchaLogin` or `requireCaptchaSignup` is on; pass its answer as `captchaToken`. The work takes a moment, off the main thread, and cancelling the coroutine stops it.

**Signing in**

- `signInWithPassword`, `requestEmailCode` and `signInWithEmailCode`, `signInWithSsoRecoveryCode` and `signUp` each answer a `SignInStep`: `SignedIn`, or the next step it asks for. An unverified address is `VerifyEmail`, not an error, and so is every accepted sign-up.
- `signInWithPasskey(organization)` signs the person in with a passkey, from the system's prompt, with no address typed first.
- `verifyMfaCode` answers `MfaRequired` with the authenticator app's code, a recovery code, or the one `sendMfaEmailCode` emailed, and `verifyMfaWebAuthn` answers it with a passkey or security key. `rememberDevice` skips the second factor on this device for the Environment's trusted-device days: the client keeps the remembered device for the app, apart from the session, and sends it with every later sign-in, whoever signs in. Signing out leaves it; `revokeAllTrustedDevices()` forgets it.
- `enrollTotp` finishes `MfaEnrollmentRequired` with the authenticator app, `enrollWebAuthn` with a passkey or security key, and `completeProfile` finishes `ProfileCompletionRequired` with the answers it asked for. `SignupAnswer` answers one of the Environment's own fields: `Text`, `Number` or `Flag`.
- `switchOrganization(organizationId)` moves the session into another of the person's organizations, which may ask a second factor first.
- `signInWithSso` and `signInWithSocial` open the sign-in in a Custom Tab and finish it when it comes back to `returnUrl`. To open the address yourself, `ssoSignInUrl` and `socialSignInUrl` return it, and `start(url)` finishes it. `resolveSso(email)` says whether an address signs in through an organization's identity provider.
- `signOut()` forgets the session here first, then asks Canopy to end it. Whatever Canopy answers, the client is signed out; only no answer at all throws, since the session may still stand at Canopy. A refresh that finishes after the sign-out keeps nothing, and its session is ended at Canopy too. When the store cannot be read or cannot delete the session, the person is signed out all the same, and `signOut()` throws the store's error once Canopy has answered.
- Each single sign-on and social sign-in start carries a PKCE challenge (S256) from a random verifier the client keeps with the return's `state`, and `start(url)` sends that verifier to redeem the return, so a return another app on the device receives on the same custom scheme cannot be redeemed by it, nor handed to this app to sign the person in as someone else. A return kept by an earlier version of the SDK, with no verifier, finishes as `state_mismatch`: start the sign-in again. An `https` App Link verified for your app ([Redirecting through an App Link](#redirecting-through-an-app-link)) is the stronger `returnUrl` still, as no other app can claim it. Linking a social account sends no verifier: Canopy redeems a link only for the person who started it.

**Email verification, password reset and invitations**

- `verifyEmail`, `verifyEmailCode`, `resendVerificationEmail`, `checkEmailVerificationLink` and `resendVerificationLink` confirm the person's address. `requestPasswordReset`, `requestPasswordResetCode`, `checkPasswordResetLink`, `resetPassword` and `resetPasswordWithCode` reset a forgotten password.
- `getInvitation(token)` reads an invitation, and `acceptInvitation` accepts it. Accepting opens no session: the person signs in afterwards.

**The session**

- `getAccessToken()`, `refresh()`, `getSnapshot()` and `changes()` work as `CanopyClient`'s do. The snapshot's `identity`, and `getIdentity()`, name the signed-in person; `getAccessTokenClaims()` reads the access token's claims.

**The person's account**

- `getProfile()` and `updateProfile()`, `getSecurity()`, `changePassword()` and `setPassword()`, `requestEmailChange()` and `confirmEmailChange()`, `listSessions()` and the revokes, `listMfaFactors()`, `startTotpEnrollment()` and `verifyTotpEnrollment()`, `addSecurityKey()` and `addSignInPasskey()`, `removeMfaFactor()`, `regenerateRecoveryCodes()`, `listTrustedDevices()` and the revokes, `listLinkedAccounts()`, `linkSocialAccount()` and `unlinkSocialAccount()`. With nobody signed in, each throws `login_required` and sends nothing.
- A change that asks the person to prove themselves again takes a step-up proof first: `stepUpWithTotp`, `stepUpWithRecoveryCode`, `stepUpWithPassword`, `stepUpWithPasskey`, or `sendStepUpEmailCode` and `stepUpWithEmailCode`. The client holds the proof in memory and sends it with each call that needs it until it expires, the person signs out or the session ends. `hasStepUp()` says whether one is held.

**Passkeys and security keys**

Each passkey call opens the system's prompt through AndroidX Credential Manager, over an invisible activity the SDK declares, as a sign-in opens its Custom Tab. One request serves both kinds of key: a passkey saved in a password manager or on a phone nearby, and a security key over USB, NFC or Bluetooth; Canopy's options decide which the system offers. `addSecurityKey(label)` adds a key as a second factor, and `addSignInPasskey(label)` one to sign in with; both take a step-up proof first. `listMfaFactors()` lists them with the other factors, and `removeMfaFactor()` removes one.

A prompt the person closes, or one no key on the device answers, throws `CanopyError.Refused` with the code `passkey_cancelled`; a device that cannot run the prompt throws `passkey_failed`. Neither has a `status`, and nothing more is sent.

Passkeys on Android need Android 9 (API level 28) or later. With the native key, Canopy runs each passkey call under the domain the phone trusts your app with, and accepts an answer only from your own apps:

- **Which domain.** The Environment's own **Relying-party id**, once its domain serves the files that name your apps and you turn on **Use this domain for passkeys in phone apps** beside it; otherwise its active custom auth domain, which serves those files itself. For the Android app, the file is the domain's `/.well-known/assetlinks.json`, granting the app `delegate_permission/common.get_login_creds`; **Phone app files**, under the Environment's **Passkey relying party**, shows what to add to it.
- **Which apps.** Fill in **Android package name** and the **Android certificate fingerprints** of the certificates that sign the app, in the **Phone app** group of one of the Environment's active public OAuth clients. Each fingerprint is an origin Canopy accepts, and the same app signed with any other certificate is refused.
- **Whether to offer them.** `getConfig().nativePasskeysAvailable` is `true` when the Environment has a domain for its phone apps and an active public OAuth client names one. Offer passkeys in your form only while it is `true`. Otherwise every passkey call throws `CanopyError.Refused` with the code `auth.native_passkeys_unavailable` (`status` 403), and a second-factor challenge offers no passkey.
- **Which passkeys.** A passkey works only on the domain it was made for, so the app is offered the person's passkeys made for its domain, such as one made on your website when its **Relying-party id** is the same domain, and not one made for another domain.

## Sign-in form

`com.canopy-io:canopy-android-ui` is a second library, published beside the SDK at the same version: the sign-in and sign-up form, drawn in Jetpack Compose in the Environment's look and wording, signing people in through a `CanopyDirectClient`. It covers what the hosted pages do in an app: signing in by password, emailed code, passkey, single sign-on or a social provider, signing up with the Environment's own fields, verifying the address by code or by link, resetting the password by emailed code or by link, answering a second factor (an authenticator app's code, an emailed code, a recovery code, or a passkey or security key) and setting one up, the recovery codes, the profile answers owed, and invitations. It depends on Compose UI and Compose Foundation and on AndroidX Lifecycle's ViewModel, and nothing else beyond the SDK; [`canopy-ui/runtime-dependencies.txt`](canopy-ui/runtime-dependencies.txt) lists every module it adds. An app that draws its own form leaves the library out, and installing only the SDK resolves no Compose.

```kotlin
import com.canopyio.ui.CanopySignIn
import com.canopyio.ui.CanopySignInOutcome

@Composable
fun SignInScreen(client: CanopyDirectClient, showHome: () -> Unit) {
    CanopySignIn(client) { outcome ->
        if (outcome is CanopySignInOutcome.SignedIn) {
            showHome()
        }
    }
}
```

The form fills the space it is given, draws its own background and scrolls above the keyboard, so it can be a destination, a dialog or part of a layout. It never closes itself: when it reports an outcome, the app moves on. On a screen that shows a way back to signing in, such as resetting a password, the system's back goes back to signing in as that link does; on any other screen, and with only Cancel, back is the app's. It must be drawn inside an activity or fragment, whose view model store holds it. In an app built with views, `CanopySignInView` is the same form as an Android view:

```kotlin
import com.canopyio.ui.CanopySignInOptions
import com.canopyio.ui.CanopySignInView

val form = CanopySignInView(context)
form.client = client
form.options = CanopySignInOptions(showsCancel = true)
form.onOutcome = { outcome -> if (outcome is CanopySignInOutcome.SignedIn) showHome() }
container.addView(form)
```

- **Where it opens.** `start` is `CanopySignInStart.SignIn`, `CanopySignInStart.SignUp`, or `CanopySignInStart.Link(url)` for an email verification, password reset or invitation link the app was opened with, such as the data of the opening intent. Changing it starts the form over there.
- **Options.** `CanopySignInOptions` sets the `language` (else the device's first language the Environment offers, else its default), the `organization` to sign straight into, the `returnUrl` for single sign-on and social sign-in, `showsCancel` to draw a Cancel control for a form the app presents, and `onScreenChange`, called with each `CanopySignInScreen` the form moves to. A new `language` shows the form's words in it, on the screen it is on.
- **The outcome.** `onOutcome` is called on the main thread with `CanopySignInOutcome.SignedIn` (its `identity`, and `mfaEnrollmentPending`, the end of the grace period while the Environment requires a second factor the person has not set up) once a session is open, `CanopySignInOutcome.Cancelled` when the person presses Cancel, or `CanopySignInOutcome.Failed` with the `error` when the form could not load its configuration, wording or look; it then shows a way to try again. Every other refusal stays inside the form. The session is the client's, kept as for any other sign-in: follow `client.changes()` or call `client.getIdentity()`.
- **What it reads from the Environment.** `getConfig()` for the ways in, the sign-up fields, the languages and whether a CAPTCHA is required, which the form solves on the device before each request that needs one; `getText` for the wording, with right-to-left languages drawn mirrored; and `getTheme()` for the colors, fonts, corner radius and logo. Changing any of them in the Developer Console changes the form with no app release. It follows the device's dark theme, font size and TalkBack.
- **Under the card.** The support, terms and privacy links the branding sets are drawn under the form as on the hosted pages, followed by the attribution mark while the branding keeps it. The branding's notice and footer content are not drawn: put what they say in your own screen around the form.

**Appearance**

The form wears the Environment's branding. `CanopyFormAppearance` lays the app's own values over it: `colorScheme` to force the light or dark look, `accent`, `buttonText`, `background`, `surface` and `text` as `CanopyColorPair`s (one color, or a light and a dark one), `controlRadius` and `cardRadius` in dp, `headingFontFamily` and `bodyFontFamily`, and a `logo` painter. Every value left `null` is the Environment's own. The library does not depend on Material; to match your app's Material 3 theme, pass its colors from your own code:

```kotlin
CanopySignIn(
    client,
    appearance = CanopyFormAppearance(
        accent = CanopyColorPair(MaterialTheme.colorScheme.primary),
        buttonText = CanopyColorPair(MaterialTheme.colorScheme.onPrimary),
        background = CanopyColorPair(MaterialTheme.colorScheme.background),
        surface = CanopyColorPair(MaterialTheme.colorScheme.surface),
        text = CanopyColorPair(MaterialTheme.colorScheme.onSurface),
        controlRadius = 12f,
    ),
    onOutcome = onOutcome,
)
```

`MaterialTheme.colorScheme` is the scheme your theme shows now, so these colors change with it. If your app chooses light or dark itself rather than following the device, pass the same choice as `colorScheme`.

**What the app declares**

- **The return address.** Single sign-on and social sign-in open a Custom Tab and come back to `returnUrl`: one of the Environment's SSO return URLs, such as `com.example.app:/sso`, whose scheme is the `canopyRedirectScheme` placeholder, so `CanopyRedirectActivity` receives it ([Build settings](#build-settings)), or an `https` App Link added to its intent filter ([Redirecting through an App Link](#redirecting-through-an-app-link)). Without `returnUrl` the form leaves those buttons out. Closing the tab returns to the same screen.
- **Passkeys.** The form offers a passkey on the sign-in screen, and a passkey or security key for a second factor and for setting one up, only while the Environment allows it, `nativePasskeysAvailable` is `true` and the device runs Android 9 or later; otherwise those buttons are absent. The Environment's domain serves the `/.well-known/assetlinks.json` that names your app, as described under [Direct API](#direct-api). A prompt the person closes, or one no key answers, says so on the screen it was opened from.
- **Secrets on the screen.** While recovery codes or an authenticator app's key are on the screen, on Android 13 and later the form turns off the activity's picture in the Recents screen (`setRecentsScreenshotEnabled(false)`), so the codes do not show there, and turns it back on when they leave. Android cannot say whether the app had turned it off itself, so it is turned back on all the same: an app that keeps it off for that activity uses `FLAG_SECURE` on its window, which the form never changes. Screenshots the person takes still show the codes. Recents opened straight from the form shows the app live, codes or key included, until the person moves on; only `FLAG_SECURE` hides that. Before Android 13 the Recents picture shows them; an app that wants them hidden there sets `FLAG_SECURE` on the window while `onScreenChange` reports a screen that shows them (`CanopySignInScreen` and `CanopyAccountScreen` name them), which also blocks screenshots.
- **Links the app is opened with.** When the Environment's auth-email links point at your own domain (`authLinksBaseUrl` in `getConfig()`), they arrive at `/verify-email`, `/reset-password` and `/accept-invite` there. Declare an App Link for those paths on the activity that shows the form, and pass the address as `CanopySignInStart.Link(intent.data.toString())`.

**System bars and the keyboard**

The form's background fills the space it is given, and its content keeps clear of the system bars, the display cutout and the keyboard through the window insets no ancestor has consumed, scrolling the focused field into view with its error. Nothing is needed in an edge-to-edge activity that leaves insets to its content, or under a parent that keeps clear with `windowInsetsPadding`, `safeDrawingPadding` or `imePadding`. A parent that pads the form by hand with `PaddingValues` (a `Scaffold`'s inner padding) also calls `consumeWindowInsets` with them, so the form does not keep clear of the same bars twice.

**Rotation and the process being ended**

The form keeps its place, what was typed and any request under way through a rotation or another configuration change. When the system ends the app's process in the background, the form comes back on the screen it was on with the address typed, the names and the sign-up answers; a screen opened from a link reads the link again. A second-factor challenge, setting one up, the recovery codes and finishing a profile hold a token only for the sign-in under way, so the form opens on signing in again. No password, code, recovery code or token is ever saved. Taken out of composition for any other reason (the person signed in and the app moved on), the form is finished, and the next one starts fresh.

## Account form

The same library draws the account form: the signed-in person's security settings and profile, in the Environment's look and the account form's wording, for the person signed in on a `CanopyDirectClient`. It covers what the hosted security pages do in an app: how the person signs in (the address, changed with a code sent to the new one; the password, changed or set for the first time; passkeys to sign in with; linked social accounts), two-step verification (an authenticator app, security keys, recovery codes), the sessions open on other devices and the trusted devices, and the profile fields the Environment lets the person see and change. Proving who you are again, before a change that asks for it, happens inside the form.

```kotlin
import com.canopyio.ui.CanopyAccount
import com.canopyio.ui.CanopyAccountOutcome

@Composable
fun AccountScreen(client: CanopyDirectClient, showSignIn: () -> Unit) {
    CanopyAccount(client) { outcome ->
        showSignIn()
    }
}
```

Like the sign-in form, it fills the space it is given, draws its own background, scrolls above the keyboard, must be drawn inside an activity or fragment, and never closes itself. It has no Cancel control: the app's own navigation leaves it. On a change screen the system's back goes back to the security settings, as **Back to Security settings** does; on the tabs, back is the app's. In an app built with views, `CanopyAccountView` is the same form as an Android view, with `client`, `options`, `appearance` and `onOutcome` to set.

- **Where it opens.** `CanopyAccountOptions.initialScreen` is `CanopyAccountStart.SECURITY` (the default) or `CanopyAccountStart.PROFILE`; tabs move between the two.
- **Options.** `CanopyAccountOptions` also sets the `language` (else the device's first language the Environment offers, else its default; emails the form sends are written in it), the `returnUrl` linking a social account comes back to, and `onScreenChange`, called with each `CanopyAccountScreen` the form moves to.
- **The outcome.** `onOutcome` is called on the main thread, once, with `CanopyAccountOutcome.SESSION_ENDED` when there is no session to show or it ends while the form is open, or `CanopyAccountOutcome.SIGNED_OUT_EVERYWHERE` when the person signs out everywhere, this device included. The form then says so and goes nowhere; the app decides where to send the person. Every other refusal stays inside the form.
- **The profile.** It shows the Environment's own fields the person may see and lets them change only those they may edit; names managed elsewhere, and fields the person may only see, are shown read-only, with a line saying why. A save sends the profile's version: when the profile was changed elsewhere since it was read, the form shows the current values and says so, rather than overwriting them.
- **Phones.** Setting up an authenticator app offers **Open authenticator app** on the device, or the key to copy, rather than a QR code to scan. New recovery codes offer **Copy** and **Save or share**. A row's actions open in a menu.
- **What the app declares.** Linking a social account opens a Custom Tab and comes back to `returnUrl`, declared as for the sign-in form; without it, the accounts to link are absent. Adding a passkey or a security key, and proving who you are with one, need the same as the sign-in form's passkeys: while they are unavailable, those controls are absent.
- **Rotation and the process being ended.** The form keeps its place, what was typed and any request under way through a rotation. After the system ends the app's process, it opens again on the tab it was on, the security settings or the profile; a change screen opens on the security settings, as the proof of who you are does not survive. No password, code, recovery code or token is ever saved. Taken out of composition for any other reason, the form is finished and the proof it held is dropped.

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

A failure is a `CanopyError`, carrying the same error codes as Canopy's other SDKs, with one exception: a stored session that cannot be read, or that `signOut()` could not delete, throws the store's own error. Branch on `code`, never on a message.

- `CanopyError.Refused`: Canopy answered and refused, or the client refused what it was handed. `code` is an OAuth error (`invalid_grant`, `login_required`), the API's error code (`request.rate_limited`), or the client's own (`state_mismatch`, `invalid_token`, `invalid_issuer`, `server_error`, `session_changed`). `status` and `retryAfterSeconds` come from the response, and `needsSignIn` is true when the person has to sign in again: show your sign-in button rather than trying again silently. `details` carries what a refusal names beyond its code, and `signupFieldProblems` the sign-up fields Canopy refused (each one's `key` and why), for showing beside each field.
- `CanopyError.Unreachable`: no answer could be read from Canopy, or no browser could open the Custom Tab. A redirect is one: the SDK never follows a redirect, so a refresh token, a password or a step-up proof never reaches another address. The `reason` names the origin the redirect pointed to (never its path or query); set the `issuer` or `baseUrl` to that final address. A refresh that meets a redirect keeps the session. A `reason` never holds what an answer that could not be read said, so logging an error writes no token.
- `CanopyError.Cancelled`: the person closed the Custom Tab without finishing. Nothing changed.
- `CanopyError.UnsupportedRedirectUri`: the redirect or sign-out address cannot receive an answer on Android, such as an `http` address.

## Learn more

- [Native & Mobile Apps](https://canopy-io.com/docs/authentication/native-apps#android)
- [SDKs and Libraries](https://canopy-io.com/docs/sdks-and-libraries)

## Contributing

```bash
./gradlew assemble
./gradlew test
```

The build needs a JDK 17 or later and the Android SDK with the Android 36 platform installed. [CONTRIBUTING.md](CONTRIBUTING.md) has the full set of checks, regenerating the generated files, and releasing.

**How it stays in step with the API.** The types the SDK reads from and sends to Canopy are generated from the same [OpenAPI documents](https://canopy-io.com/openapi) that render Canopy's API reference, and CI fails when the committed types no longer match them. The session and Direct API conformance cases Canopy publishes are committed beside the tests the same way, and the tests replay each one through `CanopyClient` and `CanopyDirectClient`.

## License

MIT © Canopy IO
