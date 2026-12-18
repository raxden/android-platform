package com.raxdenstudios.platform.whatsnew.ui

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.logEvent
import com.raxdenstudios.platform.whatsnew.ui.sheet.WhatsNewCloseMethod

/**
 * Events of the what's new sheet. `version` is the version of the news shown (`WhatsNewRelease.version`, such as
 * `"1.16.0"`), not the installed one.
 */
internal interface WhatsNewTracker {

    /** Fires `whatsnew_shown` with `version` when the sheet is shown for [version]. */
    fun shown(
        version: String,
    )

    /**
     * Fires `whatsnew_closed` with `version` and `method` (`button`, `swipe` or `back`) once the sheet of [version]
     * is closed. A sheet that goes away because its activity is destroyed is not closed.
     */
    fun closed(
        version: String,
        method: WhatsNewCloseMethod,
    )
}

internal class WhatsNewTrackerImpl(
    private val firebaseAnalytics: FirebaseAnalytics,
) : WhatsNewTracker {

    override fun shown(
        version: String,
    ) {
        firebaseAnalytics.logEvent(WHATSNEW_SHOWN) {
            param("version", version)
        }
    }

    override fun closed(
        version: String,
        method: WhatsNewCloseMethod,
    ) {
        firebaseAnalytics.logEvent(WHATSNEW_CLOSED) {
            param("version", version)
            param("method", method.paramValue())
        }
    }

    // Spelled out, so renaming an enum entry never changes the values already in Analytics.
    private fun WhatsNewCloseMethod.paramValue(): String = when (this) {
        WhatsNewCloseMethod.BUTTON -> "button"
        WhatsNewCloseMethod.SWIPE -> "swipe"
        WhatsNewCloseMethod.BACK -> "back"
    }

    private companion object {
        const val WHATSNEW_SHOWN = "whatsnew_shown"
        const val WHATSNEW_CLOSED = "whatsnew_closed"
    }
}
