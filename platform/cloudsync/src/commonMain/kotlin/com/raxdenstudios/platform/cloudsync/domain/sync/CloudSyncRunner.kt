package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncErrorReason
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncEvent
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncOutcome
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Runs a [CloudSyncEngine] sync and reports it: the status shown while it runs and after it ends, the events, and what
 * to do after a failure:
 *
 * - a decision → [CloudSyncStatus.NeedsDecision] (automatic syncs wait for the user);
 * - a newer cloud save → [CloudSyncStatus.UpdateRequired];
 * - the account rejected (`401` after a token refresh: deleted or disabled elsewhere) → signed out on this device, the
 *   data on the device stays;
 * - anything worth retrying (no connection, the server busy, too many conflicts) → the changes stay pending (dirty)
 *   and the background upload is scheduled; it waits for a network and backs off exponentially. When the server said
 *   how long to wait (`Retry-After` of a `429` or `503`, see [CloudSyncFailureRules.retryAfterOf]), the upload is
 *   scheduled to start no sooner than that, replacing the one enqueued. The syncs the user starts ("Sync now") still
 *   run during the wait; when the server refuses one again, its new `Retry-After` moves the upload.
 *
 * If the sync is cancelled or throws, the status goes back to what it was before: it never stays
 * [CloudSyncStatus.Syncing].
 * The caller holds the sync lock.
 */
internal class CloudSyncRunner(
    private val cloudSyncEngine: CloudSyncEngine,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
    private val cloudAccountRepository: CloudAccountRepository,
) {

    suspend fun run(
        account: CloudUserId,
        trigger: CloudSyncTrigger,
        mode: CloudSyncMode,
    ): Answer<CloudSyncOutcome, Failure> {
        val previous = cloudSyncStateRepository.getStatus().getValueOrNull() ?: CloudSyncStatus.Idle
        cloudSyncStateRepository.setStatus(CloudSyncStatus.Syncing)
        var isReported = false
        try {
            val result = cloudSyncEngine.run(account, mode)
            when (result) {
                is Answer.Success -> onSynced(trigger, result.value)
                is Answer.Failure -> onFailed(trigger, result.value)
            }
            isReported = true
            return result
        } finally {
            // Cancelled (the worker stopped, the scope ended) or an unexpected throwable: no "Syncing" left behind.
            if (!isReported) withContext(NonCancellable) { cloudSyncStateRepository.setStatus(previous) }
        }
    }

    private suspend fun onSynced(
        trigger: CloudSyncTrigger,
        outcome: CloudSyncOutcome,
    ) {
        cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle)
        cloudSyncStateRepository.publish(CloudSyncEvent.Completed(trigger, outcome))
        outcome.restored?.let { summary -> cloudSyncStateRepository.publish(CloudSyncEvent.Restored(summary)) }
        outcome.anomalies.forEach { anomaly -> cloudSyncStateRepository.publish(CloudSyncEvent.MergeAnomaly(anomaly)) }
    }

    private suspend fun onFailed(
        trigger: CloudSyncTrigger,
        failure: Failure,
    ) {
        when (failure) {
            is CloudSyncFailure.DecisionRequired -> {
                cloudSyncStateRepository.setStatus(CloudSyncStatus.NeedsDecision(failure.decision))
                cloudSyncStateRepository.publish(CloudSyncEvent.DecisionShown(failure.decision.kind))
            }

            is CloudSyncFailure.NewerSchema -> {
                cloudSyncStateRepository.setStatus(CloudSyncStatus.UpdateRequired)
                cloudSyncStateRepository.publish(CloudSyncEvent.Failed(trigger, CloudSyncErrorReason.NEWER_SCHEMA))
            }

            is Failure.Unauthorized -> onAccountRejected(trigger)

            else -> onError(trigger, failure)
        }
    }

    private suspend fun onAccountRejected(
        trigger: CloudSyncTrigger,
    ) {
        cloudAccountRepository.signOut()
        cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle)
        cloudSyncStateRepository.publish(CloudSyncEvent.Failed(trigger, CloudSyncErrorReason.AUTH))
    }

    private suspend fun onError(
        trigger: CloudSyncTrigger,
        failure: Failure,
    ) {
        val reason = CloudSyncFailureRules.reasonOf(failure)
        cloudSyncStateRepository.setStatus(CloudSyncStatus.Failed(reason))
        cloudSyncStateRepository.publish(CloudSyncEvent.Failed(trigger, reason))
        if (CloudSyncFailureRules.isRetryable(failure)) keepPending(trigger, failure)
    }

    /** The background worker retries by itself (honouring `Retry-After` too), so it does not schedule another one. */
    private suspend fun keepPending(
        trigger: CloudSyncTrigger,
        failure: Failure,
    ) {
        cloudSyncStateRepository.markDirty()
        if (trigger == CloudSyncTrigger.BACKGROUND) return
        val retryAfter = CloudSyncFailureRules.retryAfterOf(failure)
        if (retryAfter != null) {
            cloudSyncStateRepository.scheduleUploadAfter(retryAfter)
        } else {
            cloudSyncStateRepository.scheduleUpload()
        }
    }
}
