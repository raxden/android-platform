package com.raxdenstudios.platform.cloudsync.domain.model

import com.raxdenstudios.platform.cloudsync.document.CloudSummary

/**
 * A choice only the user can make before the sync goes on. The app shows [choices] with [defaultChoice] preselected,
 * asks for an explicit confirmation of every choice that throws data away ([CloudSyncChoice.USE_CLOUD],
 * [CloudSyncChoice.USE_DEVICE]) and passes the answer to `ResolveCloudSyncDecisionUseCase`.
 */
sealed interface CloudSyncDecision {

    /** What the user can choose, in the order to show them. */
    val choices: List<CloudSyncChoice>

    /** The choice to preselect. */
    val defaultChoice: CloudSyncChoice

    /** The kind of decision, for analytics. */
    val kind: CloudSyncDecisionKind

    /**
     * First sync of a device whose data has no owner yet, while the cloud also has content: combine both (the default),
     * keep the cloud's or keep this device's. Asked once: any answer makes the account the owner.
     */
    data class FirstSync(
        val device: CloudSummary,
        val cloud: CloudSummary,
    ) : CloudSyncDecision {

        override val choices: List<CloudSyncChoice> =
            listOf(CloudSyncChoice.COMBINE, CloudSyncChoice.USE_CLOUD, CloudSyncChoice.USE_DEVICE)

        override val defaultChoice: CloudSyncChoice = CloudSyncChoice.COMBINE

        override val kind: CloudSyncDecisionKind = CloudSyncDecisionKind.FIRST_SYNC
    }

    /**
     * The data on the device belongs to another account (signed out, then signed in with a different Google account).
     * Two accounts are never merged. With content in this account's cloud ([cloud]), the user can switch to it (it
     * replaces the device's) or cancel (signs out). With an empty cloud, the user can move this device's data to the
     * account or cancel.
     */
    data class OtherAccount(
        val cloud: CloudSummary?,
    ) : CloudSyncDecision {

        override val choices: List<CloudSyncChoice> = if (cloud != null) {
            listOf(CloudSyncChoice.USE_CLOUD, CloudSyncChoice.CANCEL)
        } else {
            listOf(CloudSyncChoice.USE_DEVICE, CloudSyncChoice.CANCEL)
        }

        override val defaultChoice: CloudSyncChoice = CloudSyncChoice.CANCEL

        override val kind: CloudSyncDecisionKind = CloudSyncDecisionKind.OTHER_ACCOUNT
    }

    /**
     * The server refused the merged save because it holds less than the stored one (`422 progress_regression`). Nothing
     * was written. The user can replace the cloud with this device's data (confirmed replace), replace the device with
     * the cloud's, or cancel (automatic syncs stop until "Sync now").
     */
    data class DataRegression(
        val device: CloudSummary,
        val cloud: CloudSummary?,
    ) : CloudSyncDecision {

        override val choices: List<CloudSyncChoice> =
            listOf(CloudSyncChoice.USE_CLOUD, CloudSyncChoice.USE_DEVICE, CloudSyncChoice.CANCEL)

        override val defaultChoice: CloudSyncChoice = CloudSyncChoice.CANCEL

        override val kind: CloudSyncDecisionKind = CloudSyncDecisionKind.DATA_REGRESSION
    }
}

/** An answer to a [CloudSyncDecision]. */
enum class CloudSyncChoice {

    /** Merge the device and the cloud (nothing is lost). */
    COMBINE,

    /** Replace the data on the device with the cloud's. Needs a confirmation. */
    USE_CLOUD,

    /** Replace the cloud with the data on the device (`X-Save-Replace: confirmed`). Needs a confirmation. */
    USE_DEVICE,

    /** Leave everything as it is (see each decision for what happens next). */
    CANCEL,
}

/** The kind of a [CloudSyncDecision]. */
enum class CloudSyncDecisionKind {
    FIRST_SYNC,
    OTHER_ACCOUNT,
    DATA_REGRESSION,
}
