package com.raxdenstudios.platform.auth.di

import com.raxdenstudios.platform.auth.di.module.AuthDataDIModule
import com.raxdenstudios.platform.auth.di.module.AuthDomainDIModule
import com.raxdenstudios.platform.core.di.DILibrary
import com.raxdenstudios.platform.core.di.DIModule

/**
 * DI entry point of the account: Sign in with Google through Credential Manager on Firebase Auth. It binds the
 * use cases, the [com.raxdenstudios.platform.auth.client.AuthClient] and the internal binder that
 * [com.raxdenstudios.platform.auth.initializer.AuthActivityInitializer] attaches the resumed activity to; enable that
 * initializer in the app manifest, or the Google account picker has no activity to open on. It needs the
 * `DispatcherProvider` bound by platform-core's `CoreDILibrary`, and Firebase set up in the app (`google-services.json`
 * and the Google Services Gradle plugin).
 *
 * ## Setup
 *
 * Load it next to `CoreDILibrary`, with the web client id of the app's Firebase project. The Google Services plugin
 * generates it as `R.string.default_web_client_id` once Google sign-in is enabled in Firebase Auth:
 *
 * ```kotlin
 * val authLibrary = AuthDILibrary(googleServerClientId = getString(R.string.default_web_client_id))
 * // Pass CoreDILibrary() and authLibrary to the DI setup of the app.
 * ```
 *
 * ## Usage
 *
 * ```kotlin
 * signInWithGoogleUseCase(SignInWithGoogleUseCase.Params)
 * getIdTokenUseCase(GetIdTokenUseCase.Params()) // Authorization: Bearer <token>
 * ```
 *
 * @param googleServerClientId The OAuth client id of type "Web application" of the Firebase project (not the Android
 * client id). Google signs the ID token for it, and Firebase Auth only accepts tokens signed for it.
 * @throws IllegalArgumentException if [googleServerClientId] is blank.
 */
class AuthDILibrary(
    private val googleServerClientId: String,
) : DILibrary {

    init {
        require(googleServerClientId.isNotBlank()) { "googleServerClientId must not be blank" }
    }

    override fun initialize() = Unit

    override fun getModules(): List<DIModule> = listOf(
        AuthDataDIModule(googleServerClientId = googleServerClientId),
        AuthDomainDIModule(),
    )
}
