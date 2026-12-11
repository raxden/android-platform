package com.raxdenstudios.platform.auth.data.datasource.remote

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.auth.domain.model.AuthIdToken
import com.raxdenstudios.platform.auth.domain.model.AuthProvider
import com.raxdenstudios.platform.auth.domain.model.AuthUser
import com.raxdenstudios.platform.auth.domain.model.AuthUserId
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * The Firebase Auth account of the app. Firebase keeps the signed-in account on the device across restarts. Every
 * call that needs an account fails with [AuthFailure.NotSignedIn] without one, and never reaches Firebase.
 * Cancelling the caller cancels the wait for Firebase: a `CancellationException` is rethrown.
 */
internal interface FirebaseAuthDataSource {

    /** The signed-in account, or `null`: emits the current one at once and again on every sign-in and sign-out. */
    fun observeUser(): Flow<Answer<AuthUser?, Failure>>

    /** The signed-in account now, or `null`. */
    fun getCurrentUser(): Answer<AuthUser?, Failure>

    /** Signs in to Firebase with a Google ID token, creating the account the first time, and returns it. */
    suspend fun signInWithGoogle(
        googleIdToken: String,
    ): Answer<AuthUser, Failure>

    /**
     * Confirms the signed-in account with a fresh Google ID token, as Firebase asks before deleting it.
     * [AuthFailure.AccountMismatch] when the token belongs to another account.
     */
    suspend fun reauthenticateWithGoogle(
        googleIdToken: String,
    ): Answer<Unit, Failure>

    /** The ID token of the signed-in account: the cached one while it is valid, unless [forceRefresh]. */
    suspend fun getIdToken(
        forceRefresh: Boolean,
    ): Answer<AuthIdToken, Failure>

    /** Deletes the signed-in account from Firebase Auth, which also signs it out. */
    suspend fun deleteUser(): Answer<Unit, Failure>

    /** Signs out of Firebase on this device. The account is kept in Firebase. */
    fun signOut(): Answer<Unit, Failure>
}

internal class FirebaseAuthDataSourceImpl(
    private val firebaseAuth: FirebaseAuth,
) : FirebaseAuthDataSource {

    override fun observeUser(): Flow<Answer<AuthUser?, Failure>> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(
                Answer.Success(auth.currentUser?.toAuthUser()),
            )
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    override fun getCurrentUser(): Answer<AuthUser?, Failure> = Answer.Success(firebaseAuth.currentUser?.toAuthUser())

    override suspend fun signInWithGoogle(
        googleIdToken: String,
    ): Answer<AuthUser, Failure> = coRunCatching {
        val credential = GoogleAuthProvider.getCredential(googleIdToken, null)
        val user = checkNotNull(firebaseAuth.signInWithCredential(credential).await().user) {
            "Firebase returned no user"
        }
        user.toAuthUser()
    }.thenFailure { error -> error.toAuthFailure("Firebase sign-in with Google failed") }

    override suspend fun reauthenticateWithGoogle(
        googleIdToken: String,
    ): Answer<Unit, Failure> = withCurrentUser("Firebase reauthentication with Google failed") { user ->
        user.reauthenticate(GoogleAuthProvider.getCredential(googleIdToken, null)).await()
        Unit
    }

    override suspend fun getIdToken(
        forceRefresh: Boolean,
    ): Answer<AuthIdToken, Failure> = withCurrentUser("Firebase ID token could not be read") { user ->
        val token = checkNotNull(user.getIdToken(forceRefresh).await().token) { "Firebase returned no ID token" }
        AuthIdToken(token)
    }

    override suspend fun deleteUser(): Answer<Unit, Failure> =
        withCurrentUser("Firebase account could not be deleted") { user ->
            user.delete().await()
            Unit
        }

    override fun signOut(): Answer<Unit, Failure> = Answer.Success(firebaseAuth.signOut())

    private suspend fun <T> withCurrentUser(
        errorMessage: String,
        block: suspend (FirebaseUser) -> T,
    ): Answer<T, Failure> {
        val user = firebaseAuth.currentUser ?: return Answer.Failure(AuthFailure.NotSignedIn(NOT_SIGNED_IN))
        return coRunCatching { block(user) }.thenFailure { error -> error.toAuthFailure(errorMessage) }
    }

    private fun FirebaseUser.toAuthUser(): AuthUser = AuthUser(
        uid = AuthUserId(uid),
        email = email,
        displayName = displayName,
        providers = providerData.mapNotNull { userInfo -> userInfo.providerId.toAuthProvider() }.toSet(),
    )

    /** The `firebase` entry every account has, and providers this library does not know, are left out. */
    private fun String.toAuthProvider(): AuthProvider? = when (this) {
        GoogleAuthProvider.PROVIDER_ID -> AuthProvider.GOOGLE
        APPLE_PROVIDER_ID -> AuthProvider.APPLE
        PLAY_GAMES_PROVIDER_ID -> AuthProvider.PLAY_GAMES
        else -> null
    }

    private fun Throwable.toAuthFailure(
        errorMessage: String,
    ): Failure = when {
        this is FirebaseNetworkException -> Failure.Network.Connection("$errorMessage: no connection")

        this is FirebaseAuthRecentLoginRequiredException -> AuthFailure.RequiresRecentLogin(RECENT_LOGIN_REQUIRED)

        this is FirebaseAuthException && errorCode == USER_MISMATCH_ERROR_CODE ->
            AuthFailure.AccountMismatch(ACCOUNT_MISMATCH)

        this is FirebaseAuthInvalidUserException -> Failure.Unauthorized("$errorMessage: $errorCode")

        else -> toUnknownError(errorMessage)
    }

    private companion object {
        const val APPLE_PROVIDER_ID = "apple.com"
        const val PLAY_GAMES_PROVIDER_ID = "playgames.google.com"
        const val USER_MISMATCH_ERROR_CODE = "ERROR_USER_MISMATCH"
        const val NOT_SIGNED_IN = "No account is signed in"
        const val RECENT_LOGIN_REQUIRED = "Firebase asks for a recent sign-in"
        const val ACCOUNT_MISMATCH = "The Google account is not the signed-in account"
    }
}
