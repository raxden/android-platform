package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.data.repository.RemoteCloudSaveRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * "Delete account". Ask the user to confirm it before. The server deletes the save, its copies and the user of the
 * account (`DELETE /v1/account`), then the device signs out and forgets the account (the owner of the data on the
 * device is cleared, so a later sign-in with any account counts as a first sync). The data on the device stays. The
 * server deletes the user, so the provider never asks the app for a recent sign-in here.
 */
interface DeleteCloudAccountUseCase : SuspendUseCase<DeleteCloudAccountUseCase.Params, Unit> {

    data object Params
}

internal class DeleteCloudAccountUseCaseImpl(
    private val cloudSyncGuard: CloudSyncGuard,
    private val cloudAccountRepository: CloudAccountRepository,
    private val remoteCloudSaveRepository: RemoteCloudSaveRepository,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
) : DeleteCloudAccountUseCase {

    override suspend fun invoke(
        params: DeleteCloudAccountUseCase.Params,
    ): Answer<Unit, Failure> = cloudSyncStateRepository.withSyncLock {
        cloudSyncGuard.signedInUser().coFlatMap { deleteAndForget() }
    }

    private suspend fun deleteAndForget(): Answer<Unit, Failure> = remoteCloudSaveRepository.deleteAccount()
        .coFlatMap { cloudSyncStateRepository.cancelUpload() }
        .coFlatMap { cloudSyncStateRepository.updateRecord { CloudSyncRecord.empty } }
        .coFlatMap { cloudAccountRepository.signOut() }
        .coFlatMap { cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle) }
}
