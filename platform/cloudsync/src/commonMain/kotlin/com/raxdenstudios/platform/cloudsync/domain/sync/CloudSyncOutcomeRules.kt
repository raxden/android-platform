package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.platform.cloudsync.document.CloudDocument
import com.raxdenstudios.platform.cloudsync.document.CloudSummary
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDirection

/** How [CloudSyncEngine] describes a sync that ended well: its direction and a restore. */
internal object CloudSyncOutcomeRules {

    /**
     * [CloudSyncDirection.DOWN] when the device took the data of the cloud ([replacedDevice]), [CloudSyncDirection.UP]
     * when there was no cloud save or the merge left the device as it was, [CloudSyncDirection.MERGE] otherwise.
     */
    fun directionOf(
        replacedDevice: Boolean,
        device: CloudDocument,
        cloud: CloudDocument?,
        merged: CloudDocument,
    ): CloudSyncDirection = when {
        replacedDevice -> CloudSyncDirection.DOWN
        cloud == null || merged.hasSameContentAs(device) -> CloudSyncDirection.UP
        else -> CloudSyncDirection.MERGE
    }

    /** The summary of the cloud, when its content came to a device that had none. */
    fun restoredOf(
        device: CloudDocument,
        cloud: CloudDocument?,
    ): CloudSummary? = cloud?.summary?.takeIf { summary -> summary.hasContent && !device.summary.hasContent }
}
