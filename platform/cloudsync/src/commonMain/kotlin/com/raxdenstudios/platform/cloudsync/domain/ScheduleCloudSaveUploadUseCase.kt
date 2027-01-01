package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Schedules the background upload (WorkManager, with a network, exponential backoff) when there are changes left to
 * send. Call it when the app goes to the background, so they reach the cloud even if the app is closed. Does nothing,
 * and succeeds, when nothing is pending, nobody is signed in, the cloud sync is off or a decision waits for the user.
 */
interface ScheduleCloudSaveUploadUseCase : SuspendUseCase<ScheduleCloudSaveUploadUseCase.Params, Unit> {

    data object Params
}

internal class ScheduleCloudSaveUploadUseCaseImpl(
    private val cloudSyncGuard: CloudSyncGuard,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
) : ScheduleCloudSaveUploadUseCase {

    override suspend fun invoke(
        params: ScheduleCloudSaveUploadUseCase.Params,
    ): Answer<Unit, Failure> = when (cloudSyncGuard.signedInUser()) {
        is Answer.Failure -> Answer.Success(Unit)
        is Answer.Success -> scheduleIfPending()
    }

    private suspend fun scheduleIfPending(): Answer<Unit, Failure> = cloudSyncStateRepository.getRecord()
        .coFlatMap { record -> cloudSyncStateRepository.getStatus().coFlatMap { status -> schedule(record, status) } }

    private suspend fun schedule(
        record: CloudSyncRecord,
        status: CloudSyncStatus,
    ): Answer<Unit, Failure> = if (record.isDirty && !status.isWaitingForUser) {
        cloudSyncStateRepository.scheduleUpload()
    } else {
        Answer.Success(Unit)
    }
}
