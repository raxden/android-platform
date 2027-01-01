package com.raxdenstudios.platform.cloudsync.data.datasource.auth

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.domain.model.CloudIdToken
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * The account of the device. Chosen when Koin starts: the one of the platform when the build can sign in (platform-auth
 * on Android), [UnavailableCloudAuthDataSource] otherwise, so nothing needs the platform-auth bindings when they are
 * missing. iOS has none yet.
 */
internal interface CloudAuthDataSource {

    /** Whether Google sign-in is set up in this build. Never fails. */
    fun isAvailable(): Answer<Boolean, Failure>

    /** The session now and after every sign-in, sign-out and deletion. */
    fun observeSession(): Flow<Answer<CloudSession, Failure>>

    /** The current session. */
    suspend fun getSession(): Answer<CloudSession, Failure>

    /**
     * Shows the account picker and signs in. Fails with the failures of the provider as they are, except that an error
     * of the picker it could not classify becomes [CloudSyncFailure.SignInPickerFailed].
     */
    suspend fun signIn(): Answer<CloudUser, Failure>

    /**
     * Offers to sign in again only to someone who already used the app with a Google account of the device.
     * `Failure.ResourceNotFound` when there is nobody to offer it to, and then nothing was shown; otherwise it fails
     * like [signIn]. [onAccountSelected] is called when the user has chosen an account, before the sign-in ends.
     */
    suspend fun signInReturning(
        onAccountSelected: () -> Unit,
    ): Answer<CloudUser, Failure>

    suspend fun signOut(): Answer<Unit, Failure>

    /** The ID token for `Authorization: Bearer`; [forceRefresh] after the server rejected the cached one. */
    suspend fun getIdToken(
        forceRefresh: Boolean,
    ): Answer<CloudIdToken, Failure>
}

/** Google sign-in is not set up in this build: always signed out, and every call fails with `AccountUnavailable`. */
internal object UnavailableCloudAuthDataSource : CloudAuthDataSource {

    private const val UNAVAILABLE = "Google sign-in is not set up in this build"

    override fun isAvailable(): Answer<Boolean, Failure> = Answer.Success(false)

    override fun observeSession(): Flow<Answer<CloudSession, Failure>> = flowOf(Answer.Success(CloudSession.SignedOut))

    override suspend fun getSession(): Answer<CloudSession, Failure> = Answer.Success(CloudSession.SignedOut)

    override suspend fun signIn(): Answer<CloudUser, Failure> = unavailable()

    override suspend fun signInReturning(
        onAccountSelected: () -> Unit,
    ): Answer<CloudUser, Failure> = unavailable()

    override suspend fun signOut(): Answer<Unit, Failure> = Answer.Success(Unit)

    override suspend fun getIdToken(
        forceRefresh: Boolean,
    ): Answer<CloudIdToken, Failure> = unavailable()

    private fun <T> unavailable(): Answer<T, Failure> = Answer.Failure(CloudSyncFailure.AccountUnavailable(UNAVAILABLE))
}
