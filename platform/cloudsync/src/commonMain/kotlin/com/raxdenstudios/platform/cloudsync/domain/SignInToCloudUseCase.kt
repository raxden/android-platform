package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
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
 * account is signed in, whatever the sync did: its result is in the state (`ObserveCloudAccountUseCase`).
 *
 * Fails with the failures of the sign-in: on Android, `AuthFailure.Cancelled` when the user closed the picker (not an
 * error to show), `AuthFailure.NoCredential` and `AuthFailure.PlayServicesUnavailable` of platform-auth;
 * `Failure.Network.Connection`, `CloudSyncFailure.SignInPickerFailed` when the picker ended with another error of
 * Credential Manager (for example after it was left open for minutes; worth trying again), `Failure.Unknown` for
 * anything else; and with `CloudSyncFailure.Disabled` / `AccountUnavailable` without showing the picker.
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
        .coFlatMap { cloudAccountRepository.signIn() }
        .coFlatMap {
            // The session is read again under the lock: the first sync runs as whoever is signed in by then.
            cloudSyncStateRepository.withSyncLock {
                cloudSyncGuard.signedInUser().coFlatMap { user -> syncAfterSignIn(user) }
            }
        }

    private suspend fun syncAfterSignIn(
        user: CloudUser,
    ): Answer<Unit, Failure> {
        cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle)
        cloudSyncRunner.run(user.uid, CloudSyncTrigger.SIGN_IN, CloudSyncMode.AUTOMATIC)
        return Answer.Success(Unit)
    }
}
