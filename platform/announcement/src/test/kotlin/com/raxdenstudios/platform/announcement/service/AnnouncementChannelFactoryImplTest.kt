package com.raxdenstudios.platform.announcement.service

import android.app.NotificationManager
import android.content.Context
import com.raxdenstudios.platform.announcement.AnnouncementConfig
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class AnnouncementChannelFactoryImplTest {

    private val context: Context = mockk()
    private val config = AnnouncementConfig(
        topic = "news",
        notificationId = 7_304,
        smallIcon = 1,
        channelId = "announcements",
        channelName = NAME_RES,
        channelDescription = DESCRIPTION_RES,
    )

    @Before
    fun setUp() {
        every { context.getString(NAME_RES) } returns "Announcements"
        every { context.getString(DESCRIPTION_RES) } returns "News from the team"
    }

    @Test
    fun `Given a config When the channel is created Then it has the configured id`() {
        val channel = AnnouncementChannelFactoryImpl(context, config).create()

        assertEquals("announcements", channel.id)
    }

    @Test
    fun `Given string resources When the channel is created Then name and description are resolved`() {
        val channel = AnnouncementChannelFactoryImpl(context, config).create()

        assertEquals("Announcements", channel.name.toString())
        assertEquals("News from the team", channel.description)
    }

    @Test
    fun `Given no importance When the channel is created Then it is the default importance`() {
        val channel = AnnouncementChannelFactoryImpl(context, config).create()

        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
    }

    @Test
    fun `Given a custom importance When the channel is created Then it is used`() {
        val custom = config.copy(channelImportance = NotificationManager.IMPORTANCE_LOW)

        val channel = AnnouncementChannelFactoryImpl(context, custom).create()

        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
    }

    private companion object {
        const val NAME_RES = 101
        const val DESCRIPTION_RES = 102
    }
}
