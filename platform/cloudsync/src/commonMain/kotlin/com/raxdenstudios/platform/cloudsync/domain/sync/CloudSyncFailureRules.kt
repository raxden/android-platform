package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncErrorReason
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/** How the sync reacts to each [Failure]: what to show, and whether to try again later. */
internal object CloudSyncFailureRules {

    /** Upper bound of a `Retry-After`, so a wrong or hostile header cannot postpone the sync for long. */
    val MAX_RETRY_AFTER: Duration = 1.hours

    /**
     * Worth another try later (the background upload retries with an exponential backoff, waiting at least
     * [retryAfterOf] when the server said how long).
     */
    fun isRetryable(
        failure: Failure,
    ): Boolean = when (failure) {
        is Failure.Network.Connection,
        is Failure.Network.Server,
        is Failure.Network.Unknown,
        is CloudSyncFailure.RateLimited,
        is CloudSyncFailure.Unavailable,
        is CloudSyncFailure.ConflictRetriesExhausted,
        is CloudSyncFailure.SyncedDocumentNotKept,
        -> true

        else -> false
    }

    /**
     * How long the server asked to wait before the next try (`Retry-After` of a `429` or `503`), at most
     * [MAX_RETRY_AFTER] so a wrong header cannot stop the upload for days. `null` without the header (the usual
     * backoff applies) and for any other failure.
     */
    fun retryAfterOf(
        failure: Failure,
    ): Duration? {
        val seconds = when (failure) {
            is CloudSyncFailure.RateLimited -> failure.retryAfterSeconds
            is CloudSyncFailure.Unavailable -> failure.retryAfterSeconds
            else -> null
        }
        return seconds?.takeIf { value -> value > 0 }?.seconds?.coerceAtMost(MAX_RETRY_AFTER)
    }

    /** The reason shown for a sync that failed with [failure]. */
    @Suppress("CyclomaticComplexMethod") // One branch per kind of failure.
    fun reasonOf(
        failure: Failure,
    ): CloudSyncErrorReason = when (failure) {
        is Failure.Network.Connection -> CloudSyncErrorReason.NO_NETWORK

        // A cloud save deleted elsewhere also ends in a sign-out.
        is Failure.Unauthorized,
        is CloudSyncFailure.NotSignedIn,
        is CloudSyncFailure.SaveDeletedElsewhere,
        -> CloudSyncErrorReason.AUTH

        is CloudSyncFailure.ConflictRetriesExhausted, is CloudSyncFailure.VersionConflict ->
            CloudSyncErrorReason.CONFLICT_RETRIES

        is CloudSyncFailure.PayloadTooLarge -> CloudSyncErrorReason.TOO_LARGE

        is CloudSyncFailure.NewerSchema -> CloudSyncErrorReason.NEWER_SCHEMA

        is CloudSyncFailure.DataRegression -> CloudSyncErrorReason.DATA_REGRESSION

        is Failure.Network,
        is Failure.ResourceNotFound,
        is CloudSyncFailure.RateLimited,
        is CloudSyncFailure.Unavailable,
        is CloudSyncFailure.InvalidRequest,
        is CloudSyncFailure.PreconditionRequired,
        -> CloudSyncErrorReason.SERVER

        // The cloud save cannot be decoded, or the data on the device could not be read or written.
        else -> CloudSyncErrorReason.MERGE_ERROR
    }
}
