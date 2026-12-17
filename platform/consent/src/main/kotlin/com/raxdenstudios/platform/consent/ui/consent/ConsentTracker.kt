package com.raxdenstudios.platform.consent.ui.consent

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.logEvent

/** Events of the data consent screen. They only reach Analytics when the user allows usage statistics. */
internal interface ConsentTracker {

    /**
     * Fires `data_consent_answered` once the choice is saved, with `analytics` and `crash_reports` as `true` or
     * `false`. With analytics denied the event is dropped on the device, so only the yes answers are counted.
     */
    fun answered(
        isAnalyticsAllowed: Boolean,
        isCrashReportsAllowed: Boolean,
    )
}

internal class ConsentTrackerImpl(
    private val firebaseAnalytics: FirebaseAnalytics,
) : ConsentTracker {

    override fun answered(
        isAnalyticsAllowed: Boolean,
        isCrashReportsAllowed: Boolean,
    ) {
        firebaseAnalytics.logEvent(DATA_CONSENT_ANSWERED) {
            param("analytics", isAnalyticsAllowed.toString())
            param("crash_reports", isCrashReportsAllowed.toString())
        }
    }

    private companion object {
        const val DATA_CONSENT_ANSWERED = "data_consent_answered"
    }
}
