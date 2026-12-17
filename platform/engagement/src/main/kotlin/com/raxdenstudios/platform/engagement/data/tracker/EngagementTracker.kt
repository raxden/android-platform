package com.raxdenstudios.platform.engagement.data.tracker

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.logEvent

/**
 * Firebase Analytics reporting for `EngagementUseCase`, which runs from background entry points
 * (notification actions, player events) as well as from screens. Every method logs one
 * `engagement_*` event; parameters are documented on each method.
 */
internal interface EngagementTracker {

    /**
     * Fires `engagement_share_deferred` when the share prompt could not be shown because the app
     * had no resumed activity (e.g. it was in the background) and the prompt was kept pending for
     * a later call. [origin] is the trigger point of the call, sent as the `origin` param. Not
     * sent for any other reason the prompt could not be shown.
     */
    fun shareDeferred(
        origin: String,
    )
}

/** [EngagementTracker] backed by [FirebaseAnalytics]. */
internal class EngagementTrackerImpl(
    private val firebaseAnalytics: FirebaseAnalytics,
) : EngagementTracker {

    override fun shareDeferred(
        origin: String,
    ) {
        firebaseAnalytics.logEvent(ENGAGEMENT_SHARE_DEFERRED) {
            param("origin", origin)
        }
    }

    private companion object {
        const val ENGAGEMENT_SHARE_DEFERRED = "engagement_share_deferred"
    }
}
