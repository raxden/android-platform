package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSignInHandler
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
    private val cloudAccountRepository: CloudAccountRepository,
    private val cloudSignInHandler: CloudSignInHandler,
) : SignInToCloudUseCase {

    override suspend fun invoke(
        params: SignInToCloudUseCase.Params,
    ): Answer<Unit, Failure> = cloudSignInHandler.signIn { cloudAccountRepository.signIn() }
        .coFlatMap { cloudSignInHandler.runFirstSync() }
}
