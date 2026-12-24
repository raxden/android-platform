package com.raxdenstudios.platform.announcement

import android.app.NotificationManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/**
 * What each app sets for its announcements, passed to `AnnouncementDILibrary`. It holds only plain values and
 * resource ids, so the app can build it in `DIApp.provideLibs()`, where there is no `Context` yet.
 *
 * @property topic The FCM topic the app's broadcasts are sent to (`radio_news`). The device joins it while the user
 * keeps announcements on.
 * @property legacyTopics Topics older app versions used; the device leaves them once the topic is joined, and when
 * announcements are turned off.
 * @property notificationId The id of the posted notification, the same for every announcement: a new one replaces the
 * last one. Also the request code of its tap intent. Pick one no other notification of the app uses.
 * @property smallIcon The status bar icon of the notification.
 * @property channelId The id of the notification channel announcements are posted on (`radio_announcements`).
 * @property channelName The name of the channel shown in the system settings ("News and updates"), resolved in the
 * app language each time an announcement is posted.
 * @property channelDescription The description of the channel shown in the system settings, resolved the same way.
 * @property channelImportance The importance of the channel, one of the `NotificationManager.IMPORTANCE_*` values.
 * The channel is created the first time an announcement is posted; after that Android keeps the importance the user
 * chose, so a later change here has no effect on devices that already have the channel.
 */
data class AnnouncementConfig(
    val topic: String,
    val legacyTopics: List<String> = emptyList(),
    val notificationId: Int,
    @param:DrawableRes val smallIcon: Int,
    val channelId: String,
    @param:StringRes val channelName: Int,
    @param:StringRes val channelDescription: Int,
    val channelImportance: Int = NotificationManager.IMPORTANCE_DEFAULT,
)
