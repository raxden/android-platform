package com.raxdenstudios.platform.announcement.di.module

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.messaging.FirebaseMessaging
import com.raxdenstudios.platform.announcement.AnnouncementConfig
import com.raxdenstudios.platform.announcement.AnnouncementStorage
import com.raxdenstudios.platform.announcement.data.datasource.AnnouncementLogLocalDataSource
import com.raxdenstudios.platform.announcement.data.datasource.AnnouncementLogLocalDataSourceImpl
import com.raxdenstudios.platform.announcement.data.datasource.AnnouncementTopicRemoteDataSource
import com.raxdenstudios.platform.announcement.data.datasource.AnnouncementTopicRemoteDataSourceImpl
import com.raxdenstudios.platform.announcement.data.repository.AnnouncementLogRepository
import com.raxdenstudios.platform.announcement.data.repository.AnnouncementLogRepositoryImpl
import com.raxdenstudios.platform.announcement.data.repository.AnnouncementTopicRepository
import com.raxdenstudios.platform.announcement.data.repository.AnnouncementTopicRepositoryImpl
import com.raxdenstudios.platform.announcement.domain.AnnouncementsEnabledProviderImpl
import com.raxdenstudios.platform.announcement.domain.DecideAnnouncementUseCase
import com.raxdenstudios.platform.announcement.domain.DecideAnnouncementUseCaseImpl
import com.raxdenstudios.platform.announcement.domain.MarkAnnouncementShownUseCase
import com.raxdenstudios.platform.announcement.domain.MarkAnnouncementShownUseCaseImpl
import com.raxdenstudios.platform.announcement.domain.SyncAnnouncementTopicUseCase
import com.raxdenstudios.platform.announcement.domain.SyncAnnouncementTopicUseCaseImpl
import com.raxdenstudios.platform.announcement.service.AnnouncementChannelFactory
import com.raxdenstudios.platform.announcement.service.AnnouncementChannelFactoryImpl
import com.raxdenstudios.platform.announcement.service.AnnouncementMessageHandler
import com.raxdenstudios.platform.announcement.service.AnnouncementMessageHandlerImpl
import com.raxdenstudios.platform.announcement.service.AnnouncementPayloadParser
import com.raxdenstudios.platform.announcement.service.AnnouncementPayloadParserImpl
import com.raxdenstudios.platform.announcement.service.AnnouncementTracker
import com.raxdenstudios.platform.announcement.service.AnnouncementTrackerImpl
import com.raxdenstudios.platform.announcement.service.AppVersionCodeProvider
import com.raxdenstudios.platform.announcement.service.AppVersionCodeProviderImpl
import com.raxdenstudios.platform.announcement.service.DeviceLanguageProvider
import com.raxdenstudios.platform.announcement.service.DeviceLanguageProviderImpl
import com.raxdenstudios.platform.core.di.DIModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * The log of broadcasts shown lives in the module's own `SharedPreferences` file ([AnnouncementStorage]), bound under
 * a private qualifier so it never clashes with the app's preferences. `FirebaseMessaging` is not bound in Koin, and is
 * only obtained on the first FCM call. The app binds `AnnouncementDestinationResolver` and `AnnouncementUserToggle`;
 * `AnnouncementsEnabledProvider` and `AnnouncementExtraRule` are optional and resolved with `getOrNull()`, so the
 * order of the modules does not matter for them.
 */
internal class AnnouncementDIModule(
    private val config: AnnouncementConfig,
) : DIModule {

    override fun get(): Module = module {
        single(PREFERENCES) { createSharedPreferences(androidContext()) }
        announcementLog()
        announcementTopic()
        announcementMessage()
    }

    private fun Module.announcementLog() {
        factory<AnnouncementLogLocalDataSource> {
            AnnouncementLogLocalDataSourceImpl(sharedPreferences = get(PREFERENCES))
        }
        factoryOf(::AnnouncementLogRepositoryImpl) bind AnnouncementLogRepository::class
        factoryOf(::MarkAnnouncementShownUseCaseImpl) bind MarkAnnouncementShownUseCase::class
    }

    private fun Module.announcementTopic() {
        factory<AnnouncementTopicRemoteDataSource> {
            AnnouncementTopicRemoteDataSourceImpl(firebaseMessagingProvider = FirebaseMessaging::getInstance)
        }
        factory<AnnouncementTopicRepository> {
            AnnouncementTopicRepositoryImpl(remoteDataSource = get(), config = config)
        }
        factoryOf(::SyncAnnouncementTopicUseCaseImpl) bind SyncAnnouncementTopicUseCase::class
    }

    private fun Module.announcementMessage() {
        factoryOf(::AnnouncementPayloadParserImpl) bind AnnouncementPayloadParser::class
        factoryOf(::AnnouncementTrackerImpl) bind AnnouncementTracker::class
        factory<DeviceLanguageProvider> { DeviceLanguageProviderImpl(androidContext()) }
        factory<AppVersionCodeProvider> { AppVersionCodeProviderImpl(androidContext()) }
        factory<AnnouncementChannelFactory> { AnnouncementChannelFactoryImpl(androidContext(), config) }
        factory<DecideAnnouncementUseCase> {
            DecideAnnouncementUseCaseImpl(
                areNotificationsEnabledUseCase = get(),
                announcementsEnabledProvider = getOrNull() ?: AnnouncementsEnabledProviderImpl(),
                userToggle = get(),
                logRepository = get(),
                extraRule = getOrNull(),
            )
        }
        factory<AnnouncementMessageHandler> {
            AnnouncementMessageHandlerImpl(
                dispatcherProvider = get(),
                parser = get(),
                decideAnnouncementUseCase = get(),
                markAnnouncementShownUseCase = get(),
                sendNotificationUseCase = get(),
                destinationResolver = get(),
                channelFactory = get(),
                deviceLanguageProvider = get(),
                appVersionCodeProvider = get(),
                tracker = get(),
                config = config,
            )
        }
    }

    private fun createSharedPreferences(
        context: Context,
    ): SharedPreferences = context.getSharedPreferences(AnnouncementStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)

    private companion object {
        val PREFERENCES = named("platform_announcement_preferences")
    }
}
