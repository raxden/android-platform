package com.raxdenstudios.platform.cloudsync.domain.model

/**
 * The sync of a signed-in account, to show it in the settings of the app and to ask the pending decision.
 */
sealed interface CloudSyncState {

    /** Signed in, but this installation has not synced with this account yet. */
    data object NeverSynced : CloudSyncState

    /** A sync is running. */
    data object Syncing : CloudSyncState

    /** The last sync ended well at [atMillis] (epoch millis). */
    data class Synced(
        val atMillis: Long,
    ) : CloudSyncState

    /**
     * The last sync could not reach the server (no connection). The changes stay on the device and a background
     * upload runs as soon as there is a network. [lastSyncedAtMillis] is the last sync that ended well, if any.
     */
    data class Pending(
        val lastSyncedAtMillis: Long?,
    ) : CloudSyncState

    /**
     * The cloud save was written by a newer version of the app. What this version understands was merged into the
     * device, but nothing is uploaded until the app is updated.
     */
    data object UpdateRequired : CloudSyncState

    /** The last sync failed for [reason]. [lastSyncedAtMillis] is the last sync that ended well, if any. */
    data class Error(
        val reason: CloudSyncErrorReason,
        val lastSyncedAtMillis: Long?,
    ) : CloudSyncState

    /**
     * The sync stopped before writing anything because only the user can choose ([decision]). Resolve it with
     * `ResolveCloudSyncDecisionUseCase`; automatic syncs wait until then.
     */
    data class NeedsDecision(
        val decision: CloudSyncDecision,
    ) : CloudSyncState
}

/** Why a sync failed. */
enum class CloudSyncErrorReason {

    /** No connection. Retried in the background when the network is back. */
    NO_NETWORK,

    /** The account was rejected (signed out, deleted or disabled elsewhere). The device is signed out. */
    AUTH,

    /** Other devices kept writing while this one merged (`412` three times). Retried later. */
    CONFLICT_RETRIES,

    /** The save is larger than the server accepts (`413`). */
    TOO_LARGE,

    /** The cloud save is newer than this app ([CloudSyncState.UpdateRequired]). */
    NEWER_SCHEMA,

    /** The server could not answer (`429`, `503`, any other error). Retried later. */
    SERVER,

    /** The cloud save could not be read or merged, or the device could not be written. */
    MERGE_ERROR,

    /**
     * The server refused the write because it would lose data (`422 progress_regression`) and the user cancelled the
     * decision. No automatic sync runs again in this process; "Sync now" asks again.
     */
    DATA_REGRESSION,
}
