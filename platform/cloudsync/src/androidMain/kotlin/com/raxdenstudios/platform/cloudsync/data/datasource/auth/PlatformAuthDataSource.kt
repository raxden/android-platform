package com.raxdenstudios.platform.cloudsync.data.datasource.auth

import androidx.credentials.exceptions.GetCredentialException
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.then
import com.raxdenstudios.platform.auth.domain.GetIdTokenUseCase
import com.raxdenstudios.platform.auth.domain.ObserveAuthSessionUseCase
import com.raxdenstudios.platform.auth.domain.SignInReturningUserWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignInWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignOutUseCase
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.auth.domain.model.AuthSession
import com.raxdenstudios.platform.auth.domain.model.AuthUser
import com.raxdenstudios.platform.cloudsync.domain.model.CloudIdToken
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** The Google account of platform-auth (Firebase Auth and Credential Manager). It needs `AuthDILibrary`. */
internal class PlatformAuthDataSource(
    private val observeAuthSessionUseCase: ObserveAuthSessionUseCase,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase,
    private val signInReturningUserWithGoogleUseCase: SignInReturningUserWithGoogleUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val getIdTokenUseCase: GetIdTokenUseCase,
) : CloudAuthDataSource {

    override fun isAvailable(): Answer<Boolean, Failure> = Answer.Success(true)

    override fun observeSession(): Flow<Answer<CloudSession, Failure>> =
        observeAuthSessionUseCase(ObserveAuthSessionUseCase.Params).then { session -> session.toCloudSession() }

    override suspend fun getSession(): Answer<CloudSession, Failure> = observeSession().first()

    override suspend fun signIn(): Answer<CloudUser, Failure> = signInWithGoogleUseCase(SignInWithGoogleUseCase.Params)
        .then { user -> user.toCloudUser() }
        .thenFailure { failure -> failure.toSignInFailure() }

    override suspend fun signInReturning(
        onAccountSelected: () -> Unit,
    ): Answer<CloudUser, Failure> =
        signInReturningUserWithGoogleUseCase(SignInReturningUserWithGoogleUseCase.Params(onAccountSelected))
            .then { user -> user.toCloudUser() }
            .thenFailure { failure -> failure.toReturningSignInFailure() }

    override suspend fun signOut(): Answer<Unit, Failure> = signOutUseCase(SignOutUseCase.Params)

    override suspend fun getIdToken(
        forceRefresh: Boolean,
    ): Answer<CloudIdToken, Failure> = getIdTokenUseCase(GetIdTokenUseCase.Params(forceRefresh = forceRefresh))
        .then { token -> CloudIdToken(token.value) }

    private fun AuthSession.toCloudSession(): CloudSession = when (this) {
        AuthSession.SignedOut -> CloudSession.SignedOut
        is AuthSession.SignedIn -> CloudSession.SignedIn(user.toCloudUser())
    }

    private fun AuthUser.toCloudUser(): CloudUser = CloudUser(uid = CloudUserId(uid.value), email = email)

    /** Without an account to offer or without Play services, nothing was shown. */
    private fun Failure.toReturningSignInFailure(): Failure = when (this) {
        is AuthFailure.NoCredential,
        is AuthFailure.PlayServicesUnavailable,
        -> Failure.ResourceNotFound(message)

        else -> toSignInFailure()
    }

    /**
     * platform-auth maps the cancellations, the missing account and the missing provider of Credential Manager, and
     * returns any other of its errors (`GetCredentialUnknownException`, `GetCredentialCustomException`…) as
     * `Failure.Unknown` with the exception as its cause.
     */
    private fun Failure.toSignInFailure(): Failure {
        val credentialError = (this as? Failure.Unknown)?.cause as? GetCredentialException ?: return this
        return CloudSyncFailure.SignInPickerFailed(errorType = credentialError.type, message = message)
    }
}
