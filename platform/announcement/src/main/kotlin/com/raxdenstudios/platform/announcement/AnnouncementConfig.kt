package com.raxdenstudios.platform.announcement

import android.app.NotificationChannel
import androidx.annotation.DrawableRes

/**
 * What each app sets for its announcements, passed to `AnnouncementDILibrary`.
 *
 * @property topic The FCM topic the app's broadcasts are sent to (`radio_news`). The device joins it while the user
 * keeps announcements on.
 * @property legacyTopics Topics older app versions used; the device leaves them once the topic is joined, and when
 * announcements are turned off.
 * @property notificationId The id of the posted notification, the same for every announcement: a new one replaces the
 * last one. Also the request code of its tap intent. Pick one no other notification of the app uses.
 * @property smallIcon The status bar icon of the notification.
 * @property channel The channel the notification is posted on, with its name and description already translated. It
 * is created the first time an announcement is posted.
 */
data class AnnouncementConfig(
    val topic: String,
    val legacyTopics: List<String> = emptyList(),
    val notificationId: Int,
    @DrawableRes val smallIcon: Int,
    val channel: NotificationChannel,
)
