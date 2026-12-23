package com.raxdenstudios.platform.announcement.domain.model

import java.time.LocalDate

/**
 * What the module remembers about the broadcasts already shown, to apply the one a day limit and the id dedup. Direct
 * messages are never recorded here.
 *
 * @property lastBroadcastDay The local day the last broadcast was shown; `null` when none was.
 * @property shownIds The ids of the last broadcasts shown, oldest first, at most
 * [com.raxdenstudios.platform.announcement.AnnouncementStorage.MAX_SHOWN_IDS].
 */
internal data class AnnouncementLog(
    val lastBroadcastDay: LocalDate?,
    val shownIds: List<AnnouncementId>,
) {

    companion object {

        /** Nothing shown yet. */
        val Empty = AnnouncementLog(
            lastBroadcastDay = null,
            shownIds = emptyList(),
        )
    }
}
