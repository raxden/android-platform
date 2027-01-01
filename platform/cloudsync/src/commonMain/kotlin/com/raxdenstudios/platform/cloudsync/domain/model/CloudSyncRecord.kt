package com.raxdenstudios.platform.cloudsync.domain.model

import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId

/**
 * What the device remembers of the sync across restarts (preferences `cloud_save`).
 *
 * @property ownerUid The account the data on the device belongs to: set by the first sync with an account, kept after a
 * sign-out, cleared when the account is deleted. `null` while the data was never synced.
 * @property version The cloud version last read or written. `null` before the first sync, after the cloud save is
 * deleted, and from a sign-in until its first sync is recorded. With a version, a missing cloud save was deleted from
 * another device.
 * @property lastSyncedAtMillis When the last sync ended well (epoch millis).
 * @property isDirty The data on the device changed since the last sync ended well, or a sync failed and must run again.
 */
internal data class CloudSyncRecord(
    val ownerUid: CloudUserId? = null,
    val version: CloudSaveVersion? = null,
    val lastSyncedAtMillis: Long? = null,
    val isDirty: Boolean = false,
) {

    companion object {

        val empty = CloudSyncRecord()
    }
}

/** What the sync is doing in this process; not persisted (a restart syncs again and finds the same state). */
internal sealed interface CloudSyncStatus {

    /** Nothing running; the state comes from the [CloudSyncRecord]. */
    data object Idle : CloudSyncStatus

    data object Syncing : CloudSyncStatus

    data class Failed(
        val reason: CloudSyncErrorReason,
    ) : CloudSyncStatus

    data object UpdateRequired : CloudSyncStatus

    data class NeedsDecision(
        val decision: CloudSyncDecision,
    ) : CloudSyncStatus

    /** Whether automatic syncs must wait for the user: a decision, or a regression the user cancelled. */
    val isWaitingForUser: Boolean
        get() = this is NeedsDecision || (this is Failed && reason == CloudSyncErrorReason.DATA_REGRESSION)
}
