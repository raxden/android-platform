package com.raxdenstudios.platform.cloudsync.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkRequest
import androidx.work.WorkerParameters
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.platform.cloudsync.data.executor.CloudSyncWorkExecutor
import com.raxdenstudios.platform.cloudsync.domain.SyncCloudSaveUseCase
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncFailureRules
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.withContext
import timber.log.Timber
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Uploads the changes left pending ([CloudSyncTrigger.BACKGROUND]) once there is a network, also after the app was
 * closed. A failure worth retrying (no connection, the server busy, too many conflicts) is retried by WorkManager with
 * an exponential backoff, at most [MAX_ATTEMPTS] times; any other outcome ends the work (a decision or a newer cloud
 * save wait for the user, and nothing runs while signed out or with the switch off).
 *
 * When the server asks to wait longer than the next backoff (`Retry-After` of a `429` or `503`, capped by
 * [CloudSyncFailureRules.retryAfterOf]), the worker chains a new run after that wait
 * ([CloudSyncWorkExecutor.scheduleRetry]) and ends with success, passing on the attempts spent
 * ([KEY_PREVIOUS_ATTEMPTS]) so the limit still holds. That new run starts its own backoff from the initial wait.
 */
internal class CloudSyncWorker(
    context: Context,
    params: WorkerParameters,
    private val syncCloudSaveUseCase: SyncCloudSaveUseCase,
    private val cloudSyncWorkExecutor: CloudSyncWorkExecutor,
    private val dispatcherProvider: DispatcherProvider,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(dispatcherProvider.io) {
        when (val result = syncCloudSaveUseCase(SyncCloudSaveUseCase.Params(CloudSyncTrigger.BACKGROUND))) {
            is Answer.Success -> Result.success()
            is Answer.Failure -> onFailure(result.value)
        }
    }

    private suspend fun onFailure(
        failure: Failure,
    ): Result {
        Timber.w("Background cloud save upload failed: ${failure.message}")
        val attempts = inputData.getInt(KEY_PREVIOUS_ATTEMPTS, 0) + runAttemptCount
        if (!CloudSyncFailureRules.isRetryable(failure) || attempts >= MAX_ATTEMPTS) return Result.success()

        val retryAfter = CloudSyncFailureRules.retryAfterOf(failure)
        return if (retryAfter != null && retryAfter > nextBackoff()) {
            chainRetry(retryAfter, attempts + 1)
        } else {
            Result.retry()
        }
    }

    /** If the follow-up cannot be enqueued, the usual backoff is better than nothing. */
    private suspend fun chainRetry(
        delay: Duration,
        previousAttempts: Int,
    ): Result = when (cloudSyncWorkExecutor.scheduleRetry(delay, previousAttempts)) {
        is Answer.Success -> Result.success()
        is Answer.Failure -> Result.retry()
    }

    /**
     * What WorkManager waits after a [Result.retry] of this run: the initial backoff doubled for every attempt of this
     * work so far, at most [WorkRequest.MAX_BACKOFF_MILLIS].
     */
    private fun nextBackoff(): Duration {
        val factor = 1L shl runAttemptCount.coerceIn(0, MAX_BACKOFF_SHIFT)
        return (CloudSyncWorkExecutor.INITIAL_BACKOFF * factor.toDouble())
            .coerceAtMost(WorkRequest.MAX_BACKOFF_MILLIS.milliseconds)
    }

    companion object {
        /** Input data: attempts already spent by the runs this one continues (`0` for a fresh upload). */
        const val KEY_PREVIOUS_ATTEMPTS = "previous_attempts"
        private const val MAX_ATTEMPTS = 8

        /** Past this, the doubled backoff is far above WorkManager's maximum anyway. */
        private const val MAX_BACKOFF_SHIFT = 20
    }
}
