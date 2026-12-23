package com.raxdenstudios.platform.announcement.domain.rules

import com.raxdenstudios.platform.announcement.domain.model.AnnouncementAudience
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementCheck
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementDecision
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementOrigin
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementSkipReason
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementText
import java.time.LocalTime

/**
 * Whether an announcement message is shown, checked in this order:
 *
 * 1. Nothing while announcements are turned off remotely (the remote switch) or by the user in the app settings.
 * 2. Nothing when the device is not in the audience of the message ([AnnouncementAudience.matches]): its first app
 *    language and its app version code.
 * 3. Nothing when the message has no title and body in the device language nor in English ([AnnouncementText.pick]).
 * 4. Broadcast only: nothing outside [isWithinAnnouncementWindow], nothing when a broadcast was already shown today
 *    (or on a later day, after the clock moved backwards), nothing when a broadcast with the same id was shown before.
 * 5. Otherwise the announcement, in the device language.
 *
 * A [AnnouncementOrigin.Direct] message skips step 4, so a test send always shows. The permission (before) and the
 * app's extra rule (after) are checked by the message handler, not here.
 */
internal object AnnouncementRules {

    /** First local hour a broadcast is shown at. */
    const val START_HOUR = 9

    /** Local hour from which a broadcast is no longer shown (the last one is shown at 20:59). */
    const val END_HOUR = 21

    /** Shows [AnnouncementCheck.message] or skips it with the first rule above that fails. */
    fun decide(
        check: AnnouncementCheck,
    ): AnnouncementDecision {
        val text = AnnouncementText.pick(check.message, check.languageTags)
        val isBroadcast = check.origin == AnnouncementOrigin.Broadcast
        return when {
            check.isRemotelyEnabled.not() -> skip(AnnouncementSkipReason.DisabledRemotely)

            check.isUserEnabled.not() -> skip(AnnouncementSkipReason.TurnedOff)

            isInAudience(check).not() -> skip(AnnouncementSkipReason.NotInAudience)

            text == null -> skip(AnnouncementSkipReason.MissingText)

            isBroadcast && isWithinAnnouncementWindow(check.now.toLocalTime()).not() ->
                skip(AnnouncementSkipReason.OutsideDeliveryWindow)

            isBroadcast && wasBroadcastShownToday(check) -> skip(AnnouncementSkipReason.AlreadyShownToday)

            isBroadcast && wasIdShown(check) -> skip(AnnouncementSkipReason.AlreadyShownId)

            else -> AnnouncementDecision.Show(text = text)
        }
    }

    /**
     * Whether a broadcast may be shown at [time]: from [START_HOUR]:00 to just before [END_HOUR]:00 local time.
     * A broadcast reaches every time zone at once, so this keeps it out of the night.
     */
    fun isWithinAnnouncementWindow(
        time: LocalTime,
    ): Boolean = time.hour in START_HOUR until END_HOUR

    private fun isInAudience(
        check: AnnouncementCheck,
    ): Boolean = check.message.audience.matches(
        languageTag = check.languageTags.firstOrNull(),
        versionCode = check.appVersionCode,
    )

    // Today or later: a clock moved backwards must never allow a second broadcast.
    private fun wasBroadcastShownToday(
        check: AnnouncementCheck,
    ): Boolean = check.lastBroadcastDay?.let { day -> day >= check.now.toLocalDate() } ?: false

    private fun wasIdShown(
        check: AnnouncementCheck,
    ): Boolean = check.message.id in check.shownIds

    private fun skip(
        reason: AnnouncementSkipReason,
    ): AnnouncementDecision = AnnouncementDecision.Skip(reason)
}
