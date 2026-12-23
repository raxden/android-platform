package com.raxdenstudios.platform.announcement.domain

import kotlinx.coroutines.flow.Flow

/**
 * Port: the user's "News and updates" switch, owned and stored by the app (usually a toggle in its settings screen).
 * The app must bind it. While it is off the device leaves the announcements topic (`AnnouncementTopicInitializer`) and
 * a message that still arrives shows nothing (`turned_off`), also a direct one.
 */
interface AnnouncementUserToggle {

    /** Whether the user keeps announcements on now; must not throw (it runs on the FCM thread). */
    suspend fun isEnabled(): Boolean

    /** The switch and every later change of it, used to join or leave the topic. */
    fun observe(): Flow<Boolean>
}
