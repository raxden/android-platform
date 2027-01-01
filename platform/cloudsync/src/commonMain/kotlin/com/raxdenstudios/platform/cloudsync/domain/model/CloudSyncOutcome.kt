package com.raxdenstudios.platform.cloudsync.domain.model

import com.raxdenstudios.platform.cloudsync.document.CloudSummary
import com.raxdenstudios.platform.cloudsync.document.CloudSyncAnomaly

/**
 * A sync that ended well.
 *
 * @property direction Which side changed.
 * @property retries How many times the write was retried because another device wrote first (`412`).
 * @property sizeBytes Size of the compressed save written or read.
 * @property restored The content of the cloud when it came to a device that had none, `null` otherwise.
 * @property anomalies What the merge produced that is worth measuring.
 */
data class CloudSyncOutcome(
    val direction: CloudSyncDirection,
    val retries: Int,
    val sizeBytes: Int,
    val restored: CloudSummary? = null,
    val anomalies: Set<CloudSyncAnomaly> = emptySet(),
)

/** Which side a sync changed. */
enum class CloudSyncDirection {

    /** Only the cloud changed: the device held everything the cloud had (or the cloud was empty). */
    UP,

    /** Only the device changed: the cloud already held everything, so nothing was uploaded. */
    DOWN,

    /** Both changed: the merge was written to the device and uploaded. */
    MERGE,
}
