package com.raxdenstudios.platform.cloudsync.data.executor

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.cloudsync.data.worker.CloudSyncWorker
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import java.util.concurrent.TimeUnit
import kotlin.time.Duration

/** The upload as one unique work of WorkManager, done by [CloudSyncWorker]. */
internal class CloudSyncWorkExecutorImpl(
    private val workManager: WorkManager,
) : CloudSyncWorkExecutor {

    override suspend fun scheduleUpload(): Answer<Unit, Failure> = coRunCatching {
        workManager.enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP, buildUploadRequest())
        Unit
    }.thenFailure { error -> error.toUnknownError("Error scheduling the cloud save upload") }

    override suspend fun scheduleUploadAfter(
        delay: Duration,
    ): Answer<Unit, Failure> = coRunCatching {
        // The caller holds the sync lock: a worker replaced here is at most waiting for it, and would hit the server
        // before the wait is over.
        workManager.enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, buildUploadRequest(delay))
        Unit
    }.thenFailure { error -> error.toUnknownError("Error scheduling the delayed cloud save upload") }

    override suspend fun scheduleRetry(
        delay: Duration,
        previousAttempts: Int,
    ): Answer<Unit, Failure> = coRunCatching {
        // Appended to the running worker: WorkManager counts the delay from the moment that one succeeds.
        workManager.enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            buildUploadRequest(delay, previousAttempts),
        )
        Unit
    }.thenFailure { error -> error.toUnknownError("Error scheduling the cloud save upload retry") }

    override suspend fun cancelUpload(): Answer<Unit, Failure> = coRunCatching {
        workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
        Unit
    }.thenFailure { error -> error.toUnknownError("Error cancelling the cloud save upload") }

    private fun buildUploadRequest(
        delay: Duration = Duration.ZERO,
        previousAttempts: Int = 0,
    ): OneTimeWorkRequest = OneTimeWorkRequestBuilder<CloudSyncWorker>()
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setBackoffCriteria(
            BackoffPolicy.EXPONENTIAL,
            CloudSyncWorkExecutor.INITIAL_BACKOFF.inWholeSeconds,
            TimeUnit.SECONDS,
        )
        .setInitialDelay(delay.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        .setInputData(workDataOf(CloudSyncWorker.KEY_PREVIOUS_ATTEMPTS to previousAttempts))
        .build()

    companion object {
        /** Installed apps may have this work enqueued: the name never changes. */
        const val UNIQUE_WORK_NAME = "cloud_save_upload"
    }
}
