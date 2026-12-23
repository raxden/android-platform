package com.raxdenstudios.platform.announcement.service

import android.app.NotificationChannel
import android.content.Context
import com.raxdenstudios.platform.announcement.AnnouncementConfig

/**
 * Builds the [NotificationChannel] of the announcements from [AnnouncementConfig] when a notification is posted. The
 * name and description are read from the app resources at that moment, so they follow the current app language.
 */
internal interface AnnouncementChannelFactory {

    fun create(): NotificationChannel
}

internal class AnnouncementChannelFactoryImpl(
    private val context: Context,
    private val config: AnnouncementConfig,
) : AnnouncementChannelFactory {

    override fun create(): NotificationChannel = NotificationChannel(
        config.channelId,
        context.getString(config.channelName),
        config.channelImportance,
    ).apply {
        description = context.getString(config.channelDescription)
    }
}
