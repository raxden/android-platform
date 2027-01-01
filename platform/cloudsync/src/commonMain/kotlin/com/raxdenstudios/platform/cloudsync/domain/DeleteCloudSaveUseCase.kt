package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.data.repository.RemoteCloudSaveRepository
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.cloudsync.domain.sync.DeletedCloudSaveHandler
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * "Delete cloud data": deletes the account's cloud save and its copies (`DELETE /v1/save`) and signs out on this
 * device, so the next sync does not upload the data on the device again straight away. The account and the data
 * on the device stay; signing in again with the account uploads it as a new cloud save. The other devices of the
 * account sign out in their next sync (`CloudSyncEvent.SaveDeletedElsewhere`).
 */
interface DeleteCloudSaveUseCase : SuspendUseCase<DeleteCloudSaveUseCase.Params, Unit> {

    data object Params
}

internal class DeleteCloudSaveUseCaseImpl(
    private val cloudSyncGuard: CloudSyncGuard,
    private val remoteCloudSaveRepository: RemoteCloudSaveRepository,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
    private val deletedCloudSaveHandler: DeletedCloudSaveHandler,
) : DeleteCloudSaveUseCase {

    override suspend fun invoke(
        params: DeleteCloudSaveUseCase.Params,
    ): Answer<Unit, Failure> = cloudSyncStateRepository.withSyncLock {
        cloudSyncGuard.signedInUser().coFlatMap { deleteAndSignOut() }
    }

    private suspend fun deleteAndSignOut(): Answer<Unit, Failure> = remoteCloudSaveRepository.delete()
        .coFlatMap { deletedCloudSaveHandler.signOutAndForget() }
}
