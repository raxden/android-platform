package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * What the device does once the cloud save of its account no longer exists, deleted from here or from another device.
 * The data on the device and its owner stay, so signing in again with the account uploads it as a new cloud save.
 * The caller holds the sync lock.
 */
internal class DeletedCloudSaveHandler(
    private val cloudAccountRepository: CloudAccountRepository,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
) {

    /** [signOut] and then [forget]. It stops at the first step that fails. */
    suspend fun signOutAndForget(): Answer<Unit, Failure> = signOut().coFlatMap { forget() }

    /** Always before [forget]: a device signed in and without a version would upload the deleted save again. */
    suspend fun signOut(): Answer<Unit, Failure> = cloudAccountRepository.signOut()

    /** Forgets the version and the time of the last sync, and cancels the background upload. */
    suspend fun forget(): Answer<Unit, Failure> = cloudSyncStateRepository
        .updateRecord { record -> record.copy(version = null, lastSyncedAtMillis = null) }
        .coFlatMap { cloudSyncStateRepository.cancelUpload() }
        .coFlatMap { cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle) }
}
