package com.raxdenstudios.platform.cloudsync.data.executor

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The background upload of changes left pending (WorkManager on Android): one unique work that waits for a network and
 * retries with an exponential backoff. Asking again while one is enqueued keeps the one there (it reads the data
 * when it runs, so it uploads the latest), unless the server asked to wait (`Retry-After`): then the upload is
 * enqueued again so that it does not start before the wait is over.
 */
internal interface CloudSyncWorkExecutor {

    /** Enqueues the upload to run as soon as there is a network; keeps the one already enqueued, if any. */
    suspend fun scheduleUpload(): Answer<Unit, Failure>

    /**
     * Enqueues the upload to run no sooner than [delay] from now (the server's `Retry-After`), replacing the one
     * enqueued, if any, so that it cannot run before the wait is over. Called after a foreground sync; never from the
     * worker itself (see [scheduleRetry]). Replacing restarts the attempt count, which is
     * acceptable because only foreground (user-triggered) syncs call it, so it cannot loop.
     */
    suspend fun scheduleUploadAfter(
        delay: Duration,
    ): Answer<Unit, Failure>

    /**
     * Chains another run of the upload to start [delay] after the running worker ends. The worker returns success
     * instead of asking for a retry, because its own backoff cannot wait for a `Retry-After` longer than
     * it. [previousAttempts] is how many attempts were already spent, carried by the chained run so the limit of
     * attempts still holds.
     */
    suspend fun scheduleRetry(
        delay: Duration,
        previousAttempts: Int,
    ): Answer<Unit, Failure>

    suspend fun cancelUpload(): Answer<Unit, Failure>

    companion object {
        /** First wait of the exponential backoff; each retry of the same work doubles it. */
        val INITIAL_BACKOFF: Duration = 30.seconds
    }
}
