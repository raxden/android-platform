package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncMode
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncRunner
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Signs in with Google ("Continue with Google") and runs the first sync of the account ([CloudSyncTrigger.SIGN_IN]):
 * a device without content restores the cloud's without asking, a device whose data has no owner and a cloud, both with
 * content, ask once, and a device that belongs to another account asks before anything is mixed. Succeeds once the
 * account is signed in, whatever the sync did: its result is in the state (`ObserveCloudAccountUseCase`). If the
 * cloud save was deleted from another device while this one was signed out, the data on the device is uploaded as a new
 * one: signing in is asking for it.
 *
 * Fails with the failures of the sign-in: on Android, `AuthFailure.Cancelled` when the user closed the picker (not an
 * error to show), `AuthFailure.NoCredential` and `AuthFailure.PlayServicesUnavailable` of platform-auth;
 * `Failure.Network.Connection`, `CloudSyncFailure.SignInPickerFailed` when the picker ended with another error of
 * Credential Manager (for example after it was left open for minutes; worth trying again), `Failure.Unknown` for
 * anything else, also without showing the picker when the device could not prepare its sync record; and with
 * `CloudSyncFailure.Disabled` / `AccountUnavailable` without showing the picker.
 */
interface SignInToCloudUseCase : SuspendUseCase<SignInToCloudUseCase.Params, Unit> {

    data object Params
}

internal class SignInToCloudUseCaseImpl(
    private val cloudSyncGuard: CloudSyncGuard,
    private val cloudAccountRepository: CloudAccountRepository,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
    private val cloudSyncRunner: CloudSyncRunner,
) : SignInToCloudUseCase {

    override suspend fun invoke(
        params: SignInToCloudUseCase.Params,
    ): Answer<Unit, Failure> = cloudSyncGuard.checkEnabled()
        .coFlatMap { signIn() }
        .coFlatMap {
            // The session is read again under the lock: the first sync runs as whoever is signed in by then.
            cloudSyncStateRepository.withSyncLock {
                cloudSyncGuard.signedInUser().coFlatMap { user -> syncAfterSignIn(user) }
            }
        }

    /**
     * While signed out, the version is forgotten before the picker opens: another sync (the app coming back to the
     * foreground) can take the lock before the first sync does.
     */
    private suspend fun signIn(): Answer<CloudUser, Failure> {
        val isSignedOut = cloudAccountRepository.getSession().getValueOrNull() == CloudSession.SignedOut
        val prepared = if (isSignedOut) forgetVersion() else Answer.Success(Unit)
        return prepared.coFlatMap { cloudAccountRepository.signIn() }
    }

    /**
     * Without a version, a missing cloud save is not taken for one deleted elsewhere, which would sign out again. It
     * stays so until a sync is recorded, also when this one fails or asks the user. Nothing else reads the version.
     */
    private suspend fun forgetVersion(): Answer<Unit, Failure> = cloudSyncStateRepository
        .updateRecord { record -> record.copy(version = null) }
        .then { }

    private suspend fun syncAfterSignIn(
        user: CloudUser,
    ): Answer<Unit, Failure> {
        cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle)
        when (val forgotten = forgetVersion()) {
            // Syncing with the old version could sign out again: the first sync fails instead, and a later one runs.
            is Answer.Failure -> cloudSyncRunner.reportFailure(CloudSyncTrigger.SIGN_IN, forgotten.value)

            is Answer.Success -> cloudSyncRunner.run(user.uid, CloudSyncTrigger.SIGN_IN, CloudSyncMode.AUTOMATIC)
        }
        return Answer.Success(Unit)
    }
}
