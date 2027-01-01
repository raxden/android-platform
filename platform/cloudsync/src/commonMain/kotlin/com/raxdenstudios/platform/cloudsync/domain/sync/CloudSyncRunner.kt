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
 * - the cloud save deleted from another device → signed out like after "Delete cloud data" ([DeletedCloudSaveHandler])
 *   and [CloudSyncEvent.SaveDeletedElsewhere], with no retry and no [CloudSyncEvent.Failed]; the data on the device
 *   stays. If the sign-out fails, the sync fails with that failure instead, and the next one tries again;
 * - anything worth retrying (no connection, the server busy, too many conflicts, a synced document that the app could
 *   not keep) → the changes stay pending (dirty) and the background upload is scheduled; it waits for a network and
 *   backs off exponentially. When the server said how long to wait (`Retry-After` of a `429` or `503`, see
 *   [CloudSyncFailureRules.retryAfterOf]), the upload is scheduled to start no sooner than that, replacing the one
 *   enqueued. The syncs the user starts ("Sync now") still run during the wait; when the server refuses one again, its
 *   new `Retry-After` moves the upload.
 *
 * If the sync is cancelled or throws, the status goes back to what it was before: it never stays
 * [CloudSyncStatus.Syncing].
 * The caller holds the sync lock.
 */
internal class CloudSyncRunner(
    private val cloudSyncEngine: CloudSyncEngine,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
    private val cloudAccountRepository: CloudAccountRepository,
    private val deletedCloudSaveHandler: DeletedCloudSaveHandler,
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
            val result = signOutIfDeleted(cloudSyncEngine.run(account, mode))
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

    /** Reports a sync that could not even start, with [failure], like one that failed. */
    suspend fun reportFailure(
        trigger: CloudSyncTrigger,
        failure: Failure,
    ) {
        onFailed(trigger, failure)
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

            is CloudSyncFailure.SaveDeletedElsewhere -> onSaveDeletedElsewhere()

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

    /**
     * Signs out when [result] is [CloudSyncFailure.SaveDeletedElsewhere]. If the sign-out fails, returns its failure:
     * the version is still recorded, so the next sync comes back here. Once signed out, a version or an upload that
     * could not be removed does no harm: nothing syncs, and the next sign-in forgets the version.
     *
     * Not cancellable: in the background upload, cancelling the pending work cancels the coroutine that runs this.
     */
    private suspend fun signOutIfDeleted(
        result: Answer<CloudSyncOutcome, Failure>,
    ): Answer<CloudSyncOutcome, Failure> =
        if (result is Answer.Failure && result.value is CloudSyncFailure.SaveDeletedElsewhere) {
            withContext(NonCancellable) {
                when (val signOut = deletedCloudSaveHandler.signOut()) {
                    is Answer.Failure -> signOut
                    is Answer.Success -> result.also { deletedCloudSaveHandler.forget() }
                }
            }
        } else {
            result
        }

    private suspend fun onSaveDeletedElsewhere() {
        cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle)
        cloudSyncStateRepository.publish(CloudSyncEvent.SaveDeletedElsewhere)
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
