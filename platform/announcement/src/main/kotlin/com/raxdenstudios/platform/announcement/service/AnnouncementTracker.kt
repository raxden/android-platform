package com.raxdenstudios.platform.announcement.service

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.logEvent
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementSkipReason

/**
 * What happened to each announcement message: received, then either shown or nothing and why. The event names and
 * params are the ones SquareBits already sends, with `type=announcement` and the `campaign_id` (`unknown` when the
 * payload has no valid id), so every app's reports read the same. Consent is applied by platform-consent, which turns
 * Firebase Analytics collection on or off.
 */
internal interface AnnouncementTracker {

    /** An announcement message arrived; [campaignId] is `null` when its payload has no valid id. */
    fun received(
        campaignId: AnnouncementId?,
    )

    /** The announcement [campaignId] was posted. */
    fun shown(
        campaignId: AnnouncementId,
    )

    /** The announcement [campaignId] showed nothing, because of [reason]. */
    fun skipped(
        campaignId: AnnouncementId?,
        reason: AnnouncementSkipReason,
    )
}

internal class AnnouncementTrackerImpl(
    private val firebaseAnalytics: FirebaseAnalytics,
) : AnnouncementTracker {

    override fun received(
        campaignId: AnnouncementId?,
    ) {
        firebaseAnalytics.logEvent(NOTIFICATION_MESSAGE_RECEIVED) {
            param(TYPE_PARAM, ANNOUNCEMENT_TYPE)
            param(CAMPAIGN_ID_PARAM, campaignId?.value ?: UNKNOWN_CAMPAIGN)
        }
    }

    override fun shown(
        campaignId: AnnouncementId,
    ) {
        firebaseAnalytics.logEvent(NOTIFICATION_SHOWN) {
            param(TYPE_PARAM, ANNOUNCEMENT_TYPE)
            param(TIER_DAYS_PARAM, 0L)
            param(CAMPAIGN_ID_PARAM, campaignId.value)
        }
    }

    override fun skipped(
        campaignId: AnnouncementId?,
        reason: AnnouncementSkipReason,
    ) {
        firebaseAnalytics.logEvent(NOTIFICATION_SKIPPED) {
            param(TYPE_PARAM, ANNOUNCEMENT_TYPE)
            param(CAMPAIGN_ID_PARAM, campaignId?.value ?: UNKNOWN_CAMPAIGN)
            param(REASON_PARAM, reason.key)
        }
    }

    private companion object {
        const val NOTIFICATION_MESSAGE_RECEIVED = "notification_message_received"
        const val NOTIFICATION_SHOWN = "notification_shown"
        const val NOTIFICATION_SKIPPED = "notification_skipped"
        const val TYPE_PARAM = "type"
        const val CAMPAIGN_ID_PARAM = "campaign_id"
        const val TIER_DAYS_PARAM = "tier_days"
        const val REASON_PARAM = "reason"
        const val ANNOUNCEMENT_TYPE = "announcement"
        const val UNKNOWN_CAMPAIGN = "unknown"
    }
}
