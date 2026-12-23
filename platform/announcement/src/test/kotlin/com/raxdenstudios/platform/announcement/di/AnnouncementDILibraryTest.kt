package com.raxdenstudios.platform.announcement.di

import com.google.common.truth.Truth.assertThat
import com.google.firebase.analytics.FirebaseAnalytics
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.announcement.AnnouncementConfig
import com.raxdenstudios.platform.announcement.domain.AnnouncementExtraRule
import com.raxdenstudios.platform.announcement.domain.AnnouncementUserToggle
import com.raxdenstudios.platform.announcement.domain.AnnouncementsEnabledProvider
import com.raxdenstudios.platform.announcement.domain.SyncAnnouncementTopicUseCase
import com.raxdenstudios.platform.announcement.service.AnnouncementDestinationResolver
import com.raxdenstudios.platform.announcement.service.AnnouncementMessageHandler
import com.raxdenstudios.platform.device.domain.usecase.SendNotificationUseCase
import com.raxdenstudios.platform.notification.domain.AreNotificationsEnabledUseCase
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Resolves the handler through the real announcement modules. What other libraries and the app provide (dispatchers,
 * posting, permission, analytics, resolver, toggle) is replaced by test doubles.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class AnnouncementDILibraryTest {

    private var koin: Koin? = null

    @After
    fun tearDown() {
        koin?.close()
        unmockkAll()
    }

    private fun config() = AnnouncementConfig(
        topic = "news",
        notificationId = 7_304,
        smallIcon = 1,
        channelId = "announcements",
        channelName = 1,
        channelDescription = 2,
    )

    private fun otherLibraries(): Module = module {
        single<DispatcherProvider> { TestDispatcherProvider() }
        single<SendNotificationUseCase> { mockk() }
        single<AreNotificationsEnabledUseCase> { mockk() }
        single<FirebaseAnalytics> { mockk(relaxed = true) }
    }

    private fun requiredAppBindings(): Module = module {
        single<AnnouncementDestinationResolver> { mockk() }
        single<AnnouncementUserToggle> { mockk() }
    }

    private fun startKoin(
        vararg appModules: Module,
    ): Koin {
        mockkStatic(FirebaseAnalytics::class)
        val context = RuntimeEnvironment.getApplication()
        val library = AnnouncementDILibrary(config())
        return koinApplication {
            androidContext(context)
            modules(listOf(otherLibraries()) + library.getModules().map { it.get() } + appModules.toList())
        }.koin.also { koin = it }
    }

    @Test
    fun `Given the library with the app bindings When resolving the handler Then it is provided`() {
        val koin = startKoin(requiredAppBindings())

        assertThat(koin.get<AnnouncementMessageHandler>()).isNotNull()
    }

    @Test
    fun `Given no extra rule and no enabled provider When resolving the handler Then it is still provided`() {
        val koin = startKoin(requiredAppBindings())

        assertThat(koin.getOrNull<AnnouncementExtraRule>()).isNull()
        assertThat(koin.getOrNull<AnnouncementsEnabledProvider>()).isNull()
        assertThat(koin.get<AnnouncementMessageHandler>()).isNotNull()
    }

    @Test
    fun `Given an extra rule and an enabled provider from the app When resolving the handler Then it is provided`() {
        val appExtras = module {
            single<AnnouncementExtraRule> { AnnouncementExtraRule { _, _ -> null } }
            single<AnnouncementsEnabledProvider> { mockk() }
        }

        val koin = startKoin(requiredAppBindings(), appExtras)

        assertThat(koin.get<AnnouncementMessageHandler>()).isNotNull()
    }

    @Test
    fun `Given the library with the app bindings When resolving the topic sync use case Then it is provided`() {
        val koin = startKoin(requiredAppBindings())

        assertThat(koin.get<SyncAnnouncementTopicUseCase>()).isNotNull()
    }

    @Test
    fun `Given the library When asking for the modules Then there is one`() {
        assertThat(AnnouncementDILibrary(config()).getModules()).hasSize(1)
    }
}
