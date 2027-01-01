package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.platform.cloudsync.document.CloudDocument
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDecision
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId

/** How a sync pass treats the two saves. */
internal enum class CloudSyncMode {

    /** The rules of the first sync and of the owner apply: merge, or stop and ask. */
    AUTOMATIC,

    /** The user chose to combine both: merge whoever owned the device's data. */
    COMBINE,

    /** The user chose the cloud's data: it replaces the device's. */
    USE_CLOUD,

    /** The user chose this device's data: it replaces the cloud's (`X-Save-Replace: confirmed`). */
    USE_DEVICE,
}

/** What one sync pass does with the device's and the cloud's saves. */
internal sealed interface CloudSyncStep {

    /**
     * Merge both ([cloud] is `null` when the cloud is empty), write the result to the device and upload it unless the
     * cloud already holds it.
     */
    data class Merge(
        val cloud: CloudDocument?,
    ) : CloudSyncStep

    /** Write [cloud] to the device as it is. */
    data class ReplaceDevice(
        val cloud: CloudDocument,
    ) : CloudSyncStep

    /** Upload the device's save as it is, over the cloud's. */
    data object ReplaceCloud : CloudSyncStep

    /** Write nothing and let the user choose. */
    data class Ask(
        val decision: CloudSyncDecision,
    ) : CloudSyncStep
}

/**
 * The rules of the first sync and of the owner:
 *
 * | Owner of the device's data | Device | Cloud | Step |
 * |---|---|---|---|
 * | the signed-in account | any | any | merge |
 * | another account | any | any | ask ([CloudSyncDecision.OtherAccount]): two accounts are never merged |
 * | none | empty | any | merge (restores the cloud without asking) |
 * | none | content | empty | merge (uploads the device) |
 * | none | content | content | ask once ([CloudSyncDecision.FirstSync], "Combine" by default) |
 *
 * A choice of the user overrides them, except "use the cloud" when the cloud turned out empty meanwhile: the rules
 * apply again.
 */
internal object CloudSyncPlanner {

    fun plan(
        owner: CloudUserId?,
        account: CloudUserId,
        device: CloudDocument,
        cloud: CloudDocument?,
        mode: CloudSyncMode,
    ): CloudSyncStep = when (mode) {
        CloudSyncMode.COMBINE -> CloudSyncStep.Merge(cloud)

        CloudSyncMode.USE_DEVICE -> CloudSyncStep.ReplaceCloud

        CloudSyncMode.USE_CLOUD -> if (cloud != null) {
            CloudSyncStep.ReplaceDevice(cloud)
        } else {
            automatic(owner, account, device, cloud = null)
        }

        CloudSyncMode.AUTOMATIC -> automatic(owner, account, device, cloud)
    }

    private fun automatic(
        owner: CloudUserId?,
        account: CloudUserId,
        device: CloudDocument,
        cloud: CloudDocument?,
    ): CloudSyncStep {
        val deviceSummary = device.summary
        val cloudSummary = cloud?.summary?.takeIf { summary -> summary.hasContent }
        return when {
            owner == account -> CloudSyncStep.Merge(cloud)

            owner != null -> CloudSyncStep.Ask(CloudSyncDecision.OtherAccount(cloud = cloudSummary))

            deviceSummary.hasContent && cloudSummary != null ->
                CloudSyncStep.Ask(CloudSyncDecision.FirstSync(device = deviceSummary, cloud = cloudSummary))

            else -> CloudSyncStep.Merge(cloud)
        }
    }
}
