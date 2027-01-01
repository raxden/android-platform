package com.raxdenstudios.platform.cloudsync.domain.model

import com.raxdenstudios.platform.cloudsync.document.CloudSummary
import com.raxdenstudios.platform.cloudsync.document.CloudSyncAnomaly

/**
 * Something the sync did, published once as it happens (`ObserveCloudSyncEventsUseCase`), for the
 * analytics of the app and for a message such as "Your data is back". The library never tracks.
 */
sealed interface CloudSyncEvent {

    data class Completed(
        val trigger: CloudSyncTrigger,
        val outcome: CloudSyncOutcome,
    ) : CloudSyncEvent

    data class Failed(
        val trigger: CloudSyncTrigger,
        val reason: CloudSyncErrorReason,
    ) : CloudSyncEvent

    /** A device with no content received the cloud's ([summary]). */
    data class Restored(
        val summary: CloudSummary,
    ) : CloudSyncEvent

    /** A sync stopped to ask the user ([kind]). */
    data class DecisionShown(
        val kind: CloudSyncDecisionKind,
    ) : CloudSyncEvent

    /** The user answered a decision of [kind] with [choice]. */
    data class DecisionMade(
        val kind: CloudSyncDecisionKind,
        val choice: CloudSyncChoice,
    ) : CloudSyncEvent

    /** A merge produced something worth watching ([kind]). */
    data class MergeAnomaly(
        val kind: CloudSyncAnomaly,
    ) : CloudSyncEvent
}
