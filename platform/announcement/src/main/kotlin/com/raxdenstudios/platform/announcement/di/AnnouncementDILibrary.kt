package com.raxdenstudios.platform.announcement.di

import com.raxdenstudios.platform.announcement.AnnouncementConfig
import com.raxdenstudios.platform.announcement.di.module.AnnouncementDIModule
import com.raxdenstudios.platform.core.di.DILibrary
import com.raxdenstudios.platform.core.di.DIModule

/**
 * DI entry point of announcements: free-text push messages, sent to the app's topic or to one device, checked against
 * the module's rules and posted by the module (`AnnouncementMessageHandler`). Everything app-specific comes in
 * through [config] and a few interfaces the app binds.
 *
 * ## Setup
 *
 * 1. Load the library after `CoreDILibrary`, `DeviceDILibrary` and `NotificationDILibrary`, whose bindings it uses
 * (dispatchers, `SendNotificationUseCase`, `FirebaseAnalytics`, `AreNotificationsEnabledUseCase`):
 *
 * ```kotlin
 * override fun provideLibs(): List<DILibrary> = listOf(
 *     CoreDILibrary(),
 *     DeviceDILibrary(),
 *     NotificationDILibrary(),
 *     AnnouncementDILibrary(
 *         config = AnnouncementConfig(
 *             topic = "radio_news",
 *             notificationId = 7_304,
 *             smallIcon = R.drawable.ic_notification,
 *             channelId = "radio_announcements",
 *             channelName = R.string.announcements_channel_name,
 *             channelDescription = R.string.announcements_channel_description,
 *         ),
 *     ),
 * )
 * ```
 *
 * 2. Bind the app's pieces in an app module. `AnnouncementDestinationResolver` and `AnnouncementUserToggle` are
 * required; `AnnouncementsEnabledProvider` (remote switch, on when missing) and `AnnouncementExtraRule` are optional:
 *
 * ```kotlin
 * module {
 *     factoryOf(::AppAnnouncementDestinationResolver) bind AnnouncementDestinationResolver::class
 *     factoryOf(::AppAnnouncementUserToggle) bind AnnouncementUserToggle::class
 *     factoryOf(::RemoteConfigAnnouncementsEnabledProvider) bind AnnouncementsEnabledProvider::class
 * }
 * ```
 *
 * 3. Enable `AnnouncementTopicInitializer` in the app manifest (see its KDoc), so the device joins the topic.
 *
 * ## Usage
 *
 * The app's `FCMNotificationMapper` hands every `type: "announcement"` message to `AnnouncementMessageHandler.handle`
 * and returns its result (`null`).
 *
 * @param config The topic, notification id, icon and channel (id, name, description, importance) of the app.
 */
class AnnouncementDILibrary(
    private val config: AnnouncementConfig,
) : DILibrary {

    override fun initialize() = Unit

    override fun getModules(): List<DIModule> = listOf(
        AnnouncementDIModule(config),
    )
}
