package com.raxdenstudios.platform.announcement.domain.model

/** What to do with an announcement message: show it, or nothing and why. */
internal sealed interface AnnouncementDecision {

    /** Show the announcement with [text], already picked in the device language. */
    data class Show(
        val text: AnnouncementText,
    ) : AnnouncementDecision

    /** Show nothing, because of [reason]. */
    data class Skip(
        val reason: AnnouncementSkipReason,
    ) : AnnouncementDecision
}
