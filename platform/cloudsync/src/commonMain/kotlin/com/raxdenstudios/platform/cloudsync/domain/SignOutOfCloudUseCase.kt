package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Signs out on this device and stops the sync (the background upload is cancelled). The data on the device stays, and
 * so does its owner: signing in again with the same account merges without asking, and with another one asks before
 * anything is mixed. Changes made since the last sync are uploaded the next time the same account signs in.
 */
interface SignOutOfCloudUseCase : SuspendUseCase<SignOutOfCloudUseCase.Params, Unit> {

    data object Params
}

internal class SignOutOfCloudUseCaseImpl(
    private val cloudAccountRepository: CloudAccountRepository,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
) : SignOutOfCloudUseCase {

    override suspend fun invoke(
        params: SignOutOfCloudUseCase.Params,
    ): Answer<Unit, Failure> = cloudSyncStateRepository.withSyncLock {
        cloudSyncStateRepository.cancelUpload()
            .coFlatMap { cloudAccountRepository.signOut() }
            .coFlatMap { cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle) }
    }
}
