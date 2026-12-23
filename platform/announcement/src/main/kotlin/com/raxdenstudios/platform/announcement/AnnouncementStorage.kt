package com.raxdenstudios.platform.announcement

/**
 * Where the module keeps what it needs between messages: its own `SharedPreferences` file, never the app's default
 * one.
 */
internal object AnnouncementStorage {

    /** Name of the `SharedPreferences` file (`Context.MODE_PRIVATE`). */
    const val PREFERENCES_NAME = "platform_announcement"

    /** Long: the local day (epoch day) the last broadcast announcement was shown. */
    const val LAST_BROADCAST_DAY_KEY = "last_broadcast_day"

    /** String: the ids of the last broadcasts shown, oldest first, joined with [SHOWN_IDS_SEPARATOR]. */
    const val SHOWN_IDS_KEY = "shown_ids"

    /** Separator of the ids in [SHOWN_IDS_KEY]. An id never contains it. */
    const val SHOWN_IDS_SEPARATOR = ","

    /** Most ids kept in [SHOWN_IDS_KEY]; the oldest is dropped first. */
    const val MAX_SHOWN_IDS = 50
}
