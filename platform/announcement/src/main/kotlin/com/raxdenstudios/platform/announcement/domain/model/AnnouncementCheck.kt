package com.raxdenstudios.platform.announcement.domain.model

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Everything the decision of an announcement reads, gathered when the message arrives. The permission and the app's
 * extra rule are not here: the message handler checks them before and after the decision.
 *
 * @property message The announcement as sent.
 * @property origin Broadcast or direct ([AnnouncementOrigin.of]); a direct message skips the window, the one a day
 * limit and the id dedup.
 * @property languageTags The device languages, preferred first, to pick its text. The first one is also matched
 * against the [AnnouncementAudience] of the message.
 * @property appVersionCode The version code of the installed app, matched against the [AnnouncementAudience] of the
 * message; `null` when it cannot be read.
 * @property isRemotelyEnabled Whether announcements are on remotely (the remote switch).
 * @property isUserEnabled Whether the user keeps announcements on in the app settings.
 * @property now The local date and time when the message arrived.
 * @property lastBroadcastDay The local day the last broadcast was shown; `null` when none was. Only a shown broadcast
 * sets it: a skipped one does not use the day.
 * @property shownIds The ids of the last broadcasts shown, oldest first.
 */
internal data class AnnouncementCheck(
    val message: AnnouncementMessage,
    val origin: AnnouncementOrigin,
    val languageTags: List<String>,
    val appVersionCode: Long?,
    val isRemotelyEnabled: Boolean,
    val isUserEnabled: Boolean,
    val now: LocalDateTime,
    val lastBroadcastDay: LocalDate?,
    val shownIds: List<AnnouncementId>,
)
