package com.raxdenstudios.platform.announcement.domain

import com.raxdenstudios.platform.announcement.domain.model.AnnouncementMessage
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementOrigin
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementSkipReason

/**
 * Port: one more rule of the app, checked last, only when every rule of the module would show the announcement.
 * Optional: most apps bind none. SquareBits uses it to leave the day to a reminder still due
 * ([AnnouncementSkipReason.DeferredToReminder]).
 */
fun interface AnnouncementExtraRule {

    /**
     * Why [message], received as [origin], must not be shown, or `null` to show it. Runs on the FCM thread inside the
     * module's read timeout, so it must answer quickly and must not throw.
     */
    suspend fun check(
        message: AnnouncementMessage,
        origin: AnnouncementOrigin,
    ): AnnouncementSkipReason?
}
