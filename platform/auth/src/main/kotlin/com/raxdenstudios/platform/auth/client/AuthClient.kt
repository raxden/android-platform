package com.raxdenstudios.platform.auth.client

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.onFailure
import com.raxdenstudios.commons.core.ext.onSuccess
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.commons.coroutines.ext.onCoSuccess
import com.raxdenstudios.commons.coroutines.ext.then
import com.raxdenstudios.platform.auth.data.datasource.remote.FirebaseAuthDataSource
import com.raxdenstudios.platform.auth.data.datasource.remote.GoogleCredentialDataSource
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.auth.domain.model.AuthIdToken
import com.raxdenstudios.platform.auth.domain.model.AuthSession
import com.raxdenstudios.platform.auth.domain.model.AuthUser
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import timber.log.Timber

/**
 * The account of the app: an optional Firebase Auth account, signed in with Google through Credential Manager.
 * Nothing is created in Firebase until the user signs in (there is no anonymous account). Firebase and Credential
 * Manager types stay inside the library. Every call returns an `Answer` and never throws; the failures are listed in
 * [AuthFailure].
 *
 * The use cases of this library call it, and apps normally use them. An app may inject [AuthClient] directly where a
 * single contract is simpler, for example in the HTTP client that adds the ID token to its requests.
 */
interface AuthClient {

    /** Emits the current [AuthSession] at once and again on every sign-in, sign-out and deletion. Never fails. */
    fun observeSession(): Flow<Answer<AuthSession, Failure>>

    /**
     * Shows the Google account picker on the attached activity and signs in to Firebase with the chosen account,
     * creating the Firebase account the first time. The same Google account gives the same [AuthUser.uid] on every
     * platform. When another account was signed in, it is replaced: the caller compares the uids before it merges
     * any data.
     */
    suspend fun signInWithGoogle(): Answer<AuthUser, Failure>

    /**
     * Like [signInWithGoogle], but only for someone who already signed in to this app with a Google account of the
     * device, also before the app data was cleared or the app was reinstalled. The sheet lists only those accounts and
     * waits for a tap. Without any, it answers [AuthFailure.NoCredential] and shows nothing, so the app can call it
     * without the user asking for it. [onAccountSelected] is called once the user has chosen an account and the sheet
     * is closed, before Firebase signs in (a network call): show progress from then on. The sign-in may still fail.
     */
    suspend fun signInReturningUserWithGoogle(
        onAccountSelected: () -> Unit = {},
    ): Answer<AuthUser, Failure>

    /**
     * Confirms the signed-in account with Google again, as Firebase asks before deleting it
     * ([AuthFailure.RequiresRecentLogin]). [AuthFailure.NotSignedIn] without an account, and
     * [AuthFailure.AccountMismatch] when the user picks another Google account.
     */
    suspend fun reauthenticateWithGoogle(): Answer<Unit, Failure>

    /**
     * The Firebase ID token of the signed-in account, to authenticate calls to a backend. Firebase returns the cached
     * token while it is valid and refreshes it when it is about to expire; [forceRefresh] asks for a new one, for
     * example after the backend rejected the cached one. [AuthFailure.NotSignedIn] without an account.
     */
    suspend fun getIdToken(
        forceRefresh: Boolean = false,
    ): Answer<AuthIdToken, Failure>

    /**
     * Signs out on this device and forgets the Google account chosen last, so the next sign-in shows the picker. The
     * account and its data are kept. Succeeds once Firebase has signed out, even if the Google state could not be
     * cleared (that is only logged).
     */
    suspend fun signOut(): Answer<Unit, Failure>

    /**
     * Deletes the signed-in account from Firebase Auth and signs it out. Firebase asks for a recent sign-in first:
     * on [AuthFailure.RequiresRecentLogin], call [reauthenticateWithGoogle] and then this again.
     *
     * An app whose backend deletes the Firebase user itself (with the Admin SDK) does not call this: it calls the
     * backend and then [signOut].
     */
    suspend fun deleteAccount(): Answer<Unit, Failure>
}

internal class AuthClientImpl(
    private val firebaseAuthDataSource: FirebaseAuthDataSource,
    private val googleCredentialDataSource: GoogleCredentialDataSource,
) : AuthClient {

    override fun observeSession(): Flow<Answer<AuthSession, Failure>> = firebaseAuthDataSource.observeUser()
        .then { user -> user.toSession() }
        .distinctUntilChanged()

    override suspend fun signInWithGoogle(): Answer<AuthUser, Failure> =
        googleCredentialDataSource.requestGoogleIdToken()
            .coFlatMap { googleIdToken -> firebaseAuthDataSource.signInWithGoogle(googleIdToken) }

    override suspend fun signInReturningUserWithGoogle(
        onAccountSelected: () -> Unit,
    ): Answer<AuthUser, Failure> = googleCredentialDataSource.requestReturningGoogleIdToken()
        .onSuccess { onAccountSelected() }
        .coFlatMap { googleIdToken -> firebaseAuthDataSource.signInWithGoogle(googleIdToken) }

    override suspend fun reauthenticateWithGoogle(): Answer<Unit, Failure> {
        if (!isSignedIn()) return Answer.Failure(AuthFailure.NotSignedIn(NOT_SIGNED_IN))

        return googleCredentialDataSource.requestAuthorizedGoogleIdToken()
            .coFlatMap { googleIdToken -> firebaseAuthDataSource.reauthenticateWithGoogle(googleIdToken) }
    }

    override suspend fun getIdToken(
        forceRefresh: Boolean,
    ): Answer<AuthIdToken, Failure> = firebaseAuthDataSource.getIdToken(forceRefresh)

    override suspend fun signOut(): Answer<Unit, Failure> =
        firebaseAuthDataSource.signOut().onCoSuccess { clearGoogleCredentialState() }

    override suspend fun deleteAccount(): Answer<Unit, Failure> =
        firebaseAuthDataSource.deleteUser().onCoSuccess { clearGoogleCredentialState() }

    /** Reads the account without showing the picker, so a signed-out user never sees it for nothing. */
    private fun isSignedIn(): Boolean = when (val user = firebaseAuthDataSource.getCurrentUser()) {
        is Answer.Failure -> false
        is Answer.Success -> user.value != null
    }

    /** Best effort: the account is already signed out, so a failure here is logged and not returned. */
    private suspend fun clearGoogleCredentialState() {
        googleCredentialDataSource.clearCredentialState()
            .onFailure { failure -> Timber.w(failure.cause, failure.message) }
    }

    private fun AuthUser?.toSession(): AuthSession = if (this == null) {
        AuthSession.SignedOut
    } else {
        AuthSession.SignedIn(this)
    }

    private companion object {
        const val NOT_SIGNED_IN = "No account is signed in"
    }
}
