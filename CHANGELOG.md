# Changelog

Every change to the `canopy-android` library that reaches an app installing it
is recorded here, in the [Keep a Changelog](https://keepachangelog.com/en/1.1.0/)
style. Versions follow [Semantic Versioning](https://semver.org/spec/v2.0.0.html);
while the major version is 0, a minor version may change what callers write.

Each released version's section is the body of its GitHub Release, verbatim.

## [Unreleased]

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
