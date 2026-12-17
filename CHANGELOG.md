# Changelog

Every change to the `canopy-android` library that reaches an app installing it
is recorded here, in the [Keep a Changelog](https://keepachangelog.com/en/1.1.0/)
style. Versions follow [Semantic Versioning](https://semver.org/spec/v2.0.0.html);
while the major version is 0, a minor version may change what callers write.

Each released version's section is the body of its GitHub Release, verbatim.

## [Unreleased]

## [0.4.0] - 2026-12-17

### Changed

- `CanopyDirectClient` binds each single sign-on and social sign-in to itself
  with PKCE: the address `ssoSignInUrl` and `socialSignInUrl` return carries a
  `code_challenge`, the verifier is kept with the return's `state`, and
  `start(url)` sends it to redeem the return. Another app on the device that
  receives the return on the same custom scheme can no longer redeem it. A
  return started by an earlier version and finished by this one answers
  `state_mismatch`: the person starts the sign-in again. Nothing you write
  changes.
- The SDK no longer follows a redirect. When Canopy's address answers with
  one, the call throws `CanopyError.Unreachable`, whose `reason` names the
  origin the redirect pointed to (never its path or query) and asks you to set
  the `issuer` or `baseUrl` to that final address. Before, a redirect was
  followed, and a request's body and headers, such as a refresh token or a
  step-up proof, went to the address it named. A refresh that meets a
  redirect keeps the session. If your `issuer` or `baseUrl` is an address
  that redirects, set it to the final address.
- `signOut()` on `CanopyClient` forgets the session first. With no network
  the person is now signed out of the app and `signOut()` throws
  `Unreachable` when Canopy's discovery document could not be read, or when
  the revocation got no answer and the end-session tab was closed before it
  came back on `postLogoutRedirectUri`; before, it threw before forgetting
  anything and the person stayed signed in. Without a post-logout address
  closing the tab is how it ends, so the app cannot be told whether Canopy was
  reached. A refresh still under way when the person signs out has
  what it was issued given up, on `CanopyClient` (its refresh token revoked)
  and `CanopyDirectClient` (its session ended) alike; a refresh that crosses
  `switchOrganization` keeps the session.
- `signOut()` on either client signs the person out even when the stored
  session cannot be read. When `KeystoreTokenStore` cannot delete its file, it
  empties it, so the next launch starts signed out, and `signOut()` throws the
  store's `IOException` once every other step is done. Before, the failure was
  silent and the next launch restored the session.

### Fixed

- A `Retry-After` of more than a day is read as one day.
- An answer that could not be read no longer puts its text in the error's
  message: on a device the JSON parser's message holds the whole answer,
  tokens included, and apps log errors. The same holds for the other
  failures an error names, such as a Custom Tab that could not open.
- `toString()` of a sign-in step, an authenticator app's enrollment, new
  recovery codes and `CanopySignInStart.Link` prints their tokens, recovery
  codes, keys and the link's query as `<redacted>`, so an app that logs a
  result writes no secret to logcat.
- In `canopy-android-ui`, the activity's picture in the Recents screen is
  turned off while recovery codes or an authenticator app's key are on the
  screen, on Android 13 and later, and turned back on when they leave.
  Screenshots still show them, and so does Recents opened straight from the
  form, which shows the app live until the person moves on; only
  `FLAG_SECURE` hides that.
- In `canopy-android-ui`, an answer that arrives after the session ended, such
  as new recovery codes, no longer shows on the account form: the ended page
  stays.

## [0.3.1] - 2026-12-16

### Fixed

- An alert's title, its message and the message's wrapped lines are evenly
  spaced, and so are the title and description of each way to verify a
  sign-in. Before, the second text sat closer to the title than its own lines
  did to each other.
- The account form names a new authenticator app **Authenticator app** and a
  new security key **Security key** in **Name this method**, in the language
  shown, as setting one up during sign-in does, so the person may keep the
  name or change it. A passkey's name still starts empty.
- The account form's **Discard** and **Save** stay in reach while **Profile**
  has changes to save: where the save bar's place is below the room the
  screen shows, the bar is drawn at the foot of that room, above the keyboard
  while it is up, with the focused field above it, and goes back to its place
  once the changes are saved or discarded. Where the bar would take more than
  half the room, as in landscape on a small phone, it stays in its place and
  is reached by scrolling.
- The embedded forms keep the focused field, its error and its focus ring
  above the keyboard at every text size and in landscape. While a form is
  shown it sets its window to resize for the keyboard, and gives the app's
  own setting back when it closes, so the window no longer pans while the
  form also makes room, which left a blank band and fields under the
  keyboard. The screen's alert stays in view with the field where both fit;
  where only the field's box fits, the box is centred in the room left.
- The sign-in form no longer puts focus in **Work email** when it opens the
  single sign-on step with the address already filled in, as it does when
  leaving **Email** finds an organization that signs in with single sign-on
  only. No field takes the keyboard then, so a password typed straight after
  the address is never entered, and shown, in that plain-text field.
- `CanopyClient.signIn()` now finishes when Android ends the app's process
  while the Custom Tab is open. The sign-in is kept, encrypted like the
  session, until the tab answers; the redirect then closes the tab, and the
  client made in the new process begins the session (or records the refusal
  on the snapshot) and `changes()` emits. Before, the redirect was dropped:
  the tab stayed open, and the app came back signed out.
- `CanopyDirectClient`'s `listSessions`, `revokeOtherSessions`,
  `revokeAllSessions`, `listTrustedDevices` and `revokeAllTrustedDevices` are
  described as covering the person's sessions and remembered devices in the
  client's Environment, as Canopy does; their sessions in the Account's other
  Environments go on. `revokeAllSessions` ends the session here with the
  message "Every session in this Environment was ended, this one with them."

## [0.3.0] - 2026-12-09

### Added

- `com.canopy-io:canopy-android-ui`, the Embedded Sign-In Form: a new library,
  published beside the SDK at the same version, that draws Canopy's sign-in
  form in Jetpack Compose over a `CanopyDirectClient`, in the Environment's
  look and wording. `CanopySignIn` is the composable and `CanopySignInView`
  the same form as an Android view; it signs in with a password, an emailed
  code, a passkey, single sign-on (with its recovery code) and social
  providers, signs up with the Environment's own fields, confirms the email
  address by code or by link, resets a password by emailed code or by link,
  answers a second factor (an authenticator app's code, an emailed code, a
  recovery code, or a passkey or security key), sets one up and shows its
  recovery codes with Copy and Save or share, finishes a profile, and accepts
  invitations. It follows the device's language, dark theme, font size and
  TalkBack, keeps its place through rotation, comes back after the process is
  ended on the screen it was on (never with a password, code, recovery code or
  token, which are not saved), and reports `CanopySignInOutcome`.
  `CanopySignInStart.Link` opens it on an email verification, password reset
  or invitation link the app was opened from. `CanopyFormAppearance` lays the
  app's colors, corner radius, fonts and logo over the Environment's look. An
  app that installs only the SDK resolves no Compose.
- The Embedded Account Form in `com.canopy-io:canopy-android-ui`: the signed-in
  person's security settings and profile, drawn in Jetpack Compose over the
  same `CanopyDirectClient`, in the Environment's look and the account form's
  wording. `CanopyAccount` is the composable and `CanopyAccountView` the same
  form as an Android view. It changes the password or sets a first one,
  changes the address with a code sent to the new one, adds and removes an
  authenticator app (opened on the device, or its key copied), a security key
  and a passkey to sign in with, makes new recovery codes with Copy and Save or
  share, signs out other sessions or everywhere, stops trusting devices, links
  and unlinks social accounts in a Custom Tab, and edits the profile fields the
  person may change, saving with the profile's version so a change made
  elsewhere is shown rather than overwritten. Proving who you are again
  happens inside the form. `CanopyAccountOptions` sets the language, the
  screen it opens on (`CanopyAccountStart`), the `returnUrl` for linking and
  `onScreenChange`; `CanopyAccountOutcome` tells the app when the session
  ended or the person signed out everywhere. It keeps its place through
  rotation and, after the process is ended, opens on the tab it was on.
- `CanopyDirectClient`: signs a person in from a form your app draws itself,
  through Canopy's Direct API, with an Environment's publishable key marked
  native. It covers signing in with a password, an emailed code or an SSO
  recovery code, signing up with the Environment's own fields, second factors
  (answering a challenge, enrolling an authenticator app, remembering the
  device), profile completion, switching organization, email verification,
  password reset, invitations, single sign-on and social sign-in in a Custom
  Tab, and the signed-in person's own account: profile, password, address,
  sessions, second factors, recovery codes, trusted devices, step-up proofs and
  linked social accounts. Each sign-in call answers a `SignInStep`, and
  `start()`, the single sign-on and the link calls a `DirectSignInResult`.
- Passkeys and security keys in `CanopyDirectClient`, through AndroidX
  Credential Manager: `signInWithPasskey()`, `verifyMfaWebAuthn()` to answer a
  second factor, `enrollWebAuthn()` to enroll a key during sign-in, and, for the
  signed-in person, `addSecurityKey()`, `addSignInPasskey()` and
  `stepUpWithPasskey()`. One prompt serves a passkey and a security key. A
  prompt closed or answered by no key throws `passkey_cancelled`, and a device
  that cannot run it `passkey_failed`.
- `DirectAuthConfig.nativePasskeysAvailable`, read by `getConfig()`, says
  whether passkeys can run in the app with its native key. While it is
  `false`, a passkey call throws `auth.native_passkeys_unavailable` (403).
- The refresh token is kept encrypted under an Android Keystore key, as
  `CanopyClient` keeps its session, and `start()` trades it for a new access
  token at launch. Refreshing, ending and signing out behave as they do in
  `CanopyClient`, and the permission and organization calls are the same.
- `solveCaptcha()` answers the Environment's CAPTCHA on the device, for the
  calls that take a `captchaToken`.
- `getConfig()`, `getText()` and `getTheme()` read the Environment's sign-in
  methods, the form's wording in each language and its look as values, for
  drawing the form with your own views. The wording and the look are held with
  their `ETag` and asked for again with it.
- The types those calls return (`DirectAuthConfig`, `DirectIdentity`,
  `AccountProfile` and the rest) are public, in `com.canopyio`, and
  generated from the same OpenAPI document as the API reference.
- `SignupAnswer` answers one of the Environment's own sign-up fields, and
  `CanopyError.signupFieldProblems` names each field a sign-up, profile
  completion or invitation refused.
- `RefusalDetails`: what a refusal names beyond its code: the sign-up fields
  it refused, and `effectiveTo`, when the access an invitation offered ended.

- In the forms, the system's back goes back inside the form on a screen that
  shows a way back, doing what that link does: a change screen of the account
  form goes back to the security settings, and a sign-in screen with a back
  link goes back to signing in. While a request is out it does nothing, as the
  link does. On a screen with no way back, and with only Cancel, back is the
  app's, with its predictive back animation.

### Changed

- The forms' library declares `androidx.activity:activity` 1.9.0, the version
  the SDK and Compose already resolve, for the system's back; the modules an
  app resolves do not change.
- The SDK depends on `androidx.credentials:credentials` and
  `androidx.credentials:credentials-play-services-auth` 1.6.0, for the passkey
  prompts. They add the modules listed in `canopy/runtime-dependencies.txt` and
  raise `androidx.core` and `androidx.core:core-ktx` to 1.15.0 and
  `androidx.tracing` to 1.2.0.
- `CanopyError.Refused` gained a fifth value, `details`, holding the refusal's
  `RefusalDetails` or `null`. Code that constructs a `Refused`, such as a
  test's stand-in, passes it as a fifth argument (`null` when there is
  nothing more to say). Code that reads its properties changes nothing.
- `SessionSnapshot` gained a third value, `identity`, between `claims` and
  `error`: the signed-in person, as `CanopyDirectClient` knows them, and always
  `null` in `CanopyClient`'s snapshots. Code that constructs a
  `SessionSnapshot`, such as a test's stand-in, passes it, and code that
  destructures one adds a name for it; reading its properties by name changes
  nothing.

### Fixed

- In the forms, the recovery codes' Copy button says Copied beside a tick for
  two seconds after it copies, and TalkBack reads the change, as the
  authenticator key's Copy and the web form's do.
- With `CanopyFormAppearance(accent = ...)`, the main button's pressed fill,
  the secondary button's pressed fill and the selected and tinted panels are
  derived from the app's accent on the card in use, as Canopy derives them
  from the Environment's own color, rather than keeping the Environment's.
- The forms' text fields draw their selection handles and highlight in the
  form's focus color, the cursor's, rather than Compose's default blue.
- In the forms, a button's, a link's and a method row's words wrap only
  between words: at the largest text sizes a word too wide for its button is
  set smaller, down to half its size, rather than broken across two lines
  ("Contin" over "ue"). Words that fit are set as before.
- In the forms, a heading's words (the screen's heading, a section's title, a
  setup step's title and the title over a list of problems) wrap only between
  words the same way, and the account form's Security and Profile tab labels
  stay whole on their one line, set as much smaller as they must be to fit,
  never cut short. The icon beside a tab's label keeps its size. At the
  default text size nothing changes.

## [0.2.1] - 2026-12-05

### Changed

- An app compiled against API level 36 can install the SDK. 0.2.0 was built
  against API level 37 and recorded that as the level an app must compile
  against, so an app on 36 failed its build. The SDK is now built against 36,
  the level AndroidX Browser needs. Nothing you write changes, and an app
  already compiling against 37 builds as before.

## [0.2.0] - 2026-12-03

### Added

- `CanopyClient`: signs a person in through Canopy's hosted login in a Custom
  Tab, as a public OAuth client with PKCE, checking the answer's `state` and
  the ID token before keeping the session. The redirect address is a
  private-use scheme, named in the `canopyRedirectScheme` manifest placeholder,
  or an `https` App Link your app declares.
- The session is kept encrypted under an Android Keystore key
  (`KeystoreTokenStore`), or in any `TokenStore` you supply, and restored with
  `restoreSession()`. The access token is refreshed within 60 seconds of
  expiring, concurrent callers share one refresh, and `onSessionEnd` reports a
  session Canopy ended.
- `signOut()` revokes the refresh token and ends the Canopy session through its
  end-session endpoint. A sign-out made while a sign-in is finishing, or while
  a refresh is out, is never undone: `signIn()` and `refresh()` then throw
  `session_changed` and keep nothing (the late sign-in's refresh token is
  revoked), while `getAccessToken()` answers for whatever session is held by
  then.
- `checkPermission`, `checkPermissions`, `listPermissions` and
  `getPermissionState`, answered from the access token where it can say and
  otherwise by the API in batches of up to 100 checks. Every check asked within
  8 milliseconds of the first goes in the same request, so the composables of
  one screen, each checking from its own coroutine, share one request. A failed
  check is kept for 30 seconds, or longer when `Retry-After` says so.
- `listOrganizations()` and `getOrganizationsState()`, for an organization
  switcher; `SignInOptions(organization = ...)` switches.
- `getSnapshot()`, `getClaims()`, `getAccessTokenClaims()` and `changes()`, a
  `Flow`, for rendering the session.
- `CanopyError`, carrying the error codes Canopy's other SDKs use;
  `CanopyError.Cancelled` when the person closes the Custom Tab.

### Changed

- The SDK now depends on `kotlinx-coroutines` 1.11.0 and AndroidX Browser
  1.10.0, which add the modules listed in `canopy/runtime-dependencies.txt` to
  your app. Your app module must set the `canopyRedirectScheme` manifest
  placeholder, or manifest merging fails.

## [0.1.0] - 2026-12-03

### Added

- The library skeleton: the `canopy-android` library for Android 7.0
  (API level 24) and later, with `CanopySdk.VERSION` as its only public
  declaration.
