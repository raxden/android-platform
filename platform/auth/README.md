# platform-auth

This module gives an app an optional user account: Sign in with Google through Credential Manager, on Firebase Auth.
Back to the [root README](../../README.md).

The account is optional. Nothing is created in Firebase until the user signs in, and there is no anonymous account. The library returns every result as an `Answer`. Firebase and Credential Manager types stay inside the library, and it knows nothing about the app.

```kotlin
signInWithGoogleUseCase(SignInWithGoogleUseCase.Params) // AuthUser, or AuthFailure.Cancelled
getIdTokenUseCase(GetIdTokenUseCase.Params()) // AuthIdToken for "Authorization: Bearer <token>"
```

## Main ideas

| Concept | What it is | Example |
|---|---|---|
| Session (`AuthSession`) | `SignedOut` or `SignedIn(user)`. Firebase keeps it on the device across restarts. | `AuthSession.SignedIn(AuthUser(...))` |
| Account (`AuthUser`) | The Firebase `uid` (`AuthUserId`), email, display name and the linked providers. The same Google account gives the same `uid` on Android and iOS. | `AuthUser.mock` |
| Provider (`AuthProvider`) | `GOOGLE` today. `APPLE` and `PLAY_GAMES` are read when an account has them linked, but this library cannot sign in with them yet. | `setOf(AuthProvider.GOOGLE)` |
| ID token (`AuthIdToken`) | A Firebase JWT the backend verifies. It expires after one hour; Firebase refreshes it when needed. | `getIdTokenUseCase(GetIdTokenUseCase.Params(forceRefresh = true))` |
| Activity initializer (`AuthActivityInitializer`) | The Google account picker opens on top of an activity, so the library must know the resumed activity. This initializer attaches it; the app turns it on in its manifest. The use cases never take an activity. | `<meta-data android:name="...AuthActivityInitializer" .../>` |

## Set up

**1. Set up Firebase in the app.** Add `google-services.json` and the Google Services Gradle plugin. In the Firebase console, open Authentication > Sign-in method and turn on **Google**. Then add the SHA-1 fingerprints of the debug, upload and Play App Signing keys to the Android app in the Firebase project settings, and download `google-services.json` again. Without the fingerprints, Credential Manager does not return a token.

**2. Add the dependencies.** The API uses `Answer` and `SuspendUseCase`, but the library does not export their modules:

```kotlin
implementation(platform(libs.platform.bom))
implementation(libs.platform.auth) // com.raxdenstudios:platform-auth
implementation(libs.platform.core) // com.raxdenstudios:platform-core
implementation(platform(libs.commons.bom))
implementation(libs.commons.core) // com.raxdenstudios:commons-core
```

**3. Load the library with the web client id.** Sign in with Google needs the OAuth client id of type "Web application" of the Firebase project, not the Android one. The Google Services plugin generates it as `R.string.default_web_client_id` once Google sign-in is turned on. The id is never written in the library. The library needs `DispatcherProvider`, which `CoreDILibrary` binds.

```kotlin
override fun provideLibs(): List<DILibrary> = listOf(
    CoreDILibrary(),
    AuthDILibrary(googleServerClientId = getString(R.string.default_web_client_id)),
    // ...
)
```

The constructor throws `IllegalArgumentException` if the id is blank.

**4. Attach the activity.** Turn on `AuthActivityInitializer` in the app manifest. It attaches every resumed `ComponentActivity` for you. The `<manifest>` tag needs `xmlns:tools="http://schemas.android.com/tools"` for `tools:node="merge"`:

```xml
<provider
    android:name="androidx.startup.InitializationProvider"
    android:authorities="${applicationId}.androidx-startup"
    android:exported="false"
    tools:node="merge">
    <meta-data
        android:name="com.raxdenstudios.platform.auth.initializer.AuthActivityInitializer"
        android:value="androidx.startup" />
</provider>
```

This is the only way to attach the activity. Apps without App Startup are not supported.

- The initializer gets the activity binder from Koin each time an activity is resumed. While Koin is not started or `AuthDILibrary` is not loaded (for example in a build without a web client id), it does nothing and logs one Timber warning. It starts working as soon as `AuthDILibrary` is loaded. You can keep the manifest entry in every build, or remove it in builds without Google sign-in to avoid the warning.
- The activity is held weakly and released when it is destroyed. When another activity is resumed, it replaces the old one. The old one is attached again when it comes back to the front, so apps with more than one activity work.
- Sign-in and reauthentication need the attached activity to be resumed. Otherwise they fail with `Failure.ResourceNotFound`.

**5. Keep the classes after R8.** Nothing to do: Credential Manager and Firebase Auth ship their own consumer rules.

## Account lifecycle

| Action | Call | What happens |
|---|---|---|
| Sign in | `SignInWithGoogleUseCase` | Shows the sheet with the Google accounts of the device. With no account on the device, it shows the "Sign in with Google" dialog, where the user can add one. The Firebase account is created the first time. |
| Sign in again after a reinstall | `SignInReturningUserWithGoogleUseCase` | Shows the sheet only with the Google accounts that already signed in to this app, and waits for a tap. Without any, it shows nothing and answers `AuthFailure.NoCredential`, so the app can call it on its own. `onAccountSelected` runs when the sheet closes with an account, before Firebase signs in: show progress from there. Google may also hide the sheet from a returning user (it then answers `NoCredential` or `Cancelled`), so keep `SignInWithGoogleUseCase` somewhere. |
| Switch account | `SignInWithGoogleUseCase` while signed in | The new account replaces the old one. Compare the `uid`s before merging any data. |
| Sign out | `SignOutUseCase` | Signs out of Firebase and clears the Google account chosen last, so the next sign-in shows the picker. The account and its data are kept. |
| Delete | `DeleteAccountUseCase` | Deletes the Firebase user and signs out. On `AuthFailure.RequiresRecentLogin`, run `ReauthenticateWithGoogleUseCase` and call it again. |
| Delete from a backend | Backend call, then `SignOutUseCase` | When the backend deletes the Firebase user with the Admin SDK, do not call `DeleteAccountUseCase`. |

## What the calls answer

| Situation | Answer |
|---|---|
| The user closes the Google account picker, the system interrupts it, or its activity is destroyed | `AuthFailure.Cancelled`. Do not show an error. |
| No Google account was chosen, or none signed in before (`SignInReturningUserWithGoogleUseCase`) | `AuthFailure.NoCredential` |
| Google Play services is missing or too old | `AuthFailure.PlayServicesUnavailable`. The picker is not shown. |
| No signed-in account (ID token, reauthentication, deletion) | `AuthFailure.NotSignedIn`. Firebase is not called and no picker is shown. |
| Firebase asks for a recent sign-in before a deletion | `AuthFailure.RequiresRecentLogin` |
| The user reauthenticates with another Google account | `AuthFailure.AccountMismatch`. The session does not change. |
| No connection to Firebase | `Failure.Network.Connection` |
| The account was deleted, disabled or its tokens revoked | `Failure.Unauthorized`. Sign out and offer to sign in again. |
| No resumed activity for the picker | `Failure.ResourceNotFound` |
| Anything else | `Failure.Unknown`, with the exception as `cause` |

`SignOutUseCase` succeeds once Firebase has signed out. If the Google account chosen last cannot be cleared, that is only logged with Timber.

## Public API

| Type | What it does |
|---|---|
| `AuthDILibrary(googleServerClientId)` | Koin library. It binds every use case, `AuthClient` and the internal activity binder. |
| `AuthActivityInitializer` | Opt-in androidx.startup initializer. It attaches every resumed `ComponentActivity` to the library, so the Google account picker can open. Turn it on in the app manifest; sign-in needs it. |
| `AuthClient` | The single contract under the use cases: `observeSession`, `signInWithGoogle`, `signInReturningUserWithGoogle`, `reauthenticateWithGoogle`, `getIdToken(forceRefresh)`, `signOut`, `deleteAccount`. Inject it where one contract is simpler, for example in an OkHttp interceptor. |
| `AuthSession`, `AuthUser`, `AuthUserId`, `AuthProvider`, `AuthIdToken` | Domain models. |
| `AuthFailure` | `Cancelled`, `NoCredential`, `PlayServicesUnavailable`, `NotSignedIn`, `RequiresRecentLogin`, `AccountMismatch`. |
| `ObserveAuthSessionUseCase` | Emits the session now and after every sign-in, sign-out and deletion. |
| `SignInWithGoogleUseCase` | Shows the Google account picker and signs in. |
| `SignInReturningUserWithGoogleUseCase` | Offers to sign in again to a returning user; a new user sees nothing. |
| `ReauthenticateWithGoogleUseCase` | Confirms the signed-in account again, before a deletion. |
| `GetIdTokenUseCase` | Returns the ID token for a backend call. |
| `SignOutUseCase` | Signs out on this device. |
| `DeleteAccountUseCase` | Deletes the Firebase user and signs out. |

## Tests in apps

The library has no test artifact. Use mockk in tests:

```kotlin
private val signInWithGoogleUseCase: SignInWithGoogleUseCase = mockk()

coEvery { signInWithGoogleUseCase(SignInWithGoogleUseCase.Params) } returns Answer.Success(AuthUser.mock)
```

`AuthUser.mock` is a ready-made account for unit tests in apps. It is public on purpose, so an app does not need to build its own.

## See also

- [platform-core](../core/README.md): `Answer`, `CoreDILibrary`, `DIInitializer`.
- [platform-games](../games/README.md): Play Games sign-in, a separate session.
- [Root README](../../README.md)
