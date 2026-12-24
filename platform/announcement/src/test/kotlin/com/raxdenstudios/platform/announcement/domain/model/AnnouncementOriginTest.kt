package com.raxdenstudios.platform.announcement.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

internal class AnnouncementOriginTest {

    private val direct = AnnouncementMessageFixture.mock.copy(isDirectRequested = true)

    @Test
    fun `Given from is a topic Then Broadcast`() {
        val origin = AnnouncementOrigin.of(from = "/topics/radio_news", message = AnnouncementMessageFixture.mock)

        assertEquals(AnnouncementOrigin.Broadcast, origin)
    }

    @Test
    fun `Given a token sender id without direct Then Broadcast`() {
        val origin = AnnouncementOrigin.of(from = "1234567890", message = AnnouncementMessageFixture.mock)

        assertEquals(AnnouncementOrigin.Broadcast, origin)
    }

    @Test
    fun `Given a condition send from the sender id without direct Then Broadcast`() {
        // Proven on a device on 2026-12-24: a condition send carries the sender id in from, like a token send.
        val origin = AnnouncementOrigin.of(from = "1234567890", message = AnnouncementMessageFixture.mock)

        assertEquals(AnnouncementOrigin.Broadcast, origin)
    }

    @Test
    fun `Given a missing from without direct Then Broadcast`() {
        val origin = AnnouncementOrigin.of(from = null, message = AnnouncementMessageFixture.mock)

        assertEquals(AnnouncementOrigin.Broadcast, origin)
    }

    @Test
    fun `Given a token sender id and direct true Then Direct`() {
        assertEquals(AnnouncementOrigin.Direct, AnnouncementOrigin.of(from = "1234567890", message = direct))
    }

    @Test
    fun `Given a missing from and direct true Then Direct`() {
        assertEquals(AnnouncementOrigin.Direct, AnnouncementOrigin.of(from = null, message = direct))
    }

    @Test
    fun `Given direct true with a topic from Then Broadcast`() {
        assertEquals(AnnouncementOrigin.Broadcast, AnnouncementOrigin.of(from = "/topics/radio_news", message = direct))
    }

    @Test
    fun `Given direct true with an audience Then Broadcast`() {
        val message = direct.copy(audience = AnnouncementAudience(languages = listOf("es")))

        assertEquals(AnnouncementOrigin.Broadcast, AnnouncementOrigin.of(from = "1234567890", message = message))
    }

    @Test
    fun `Given a token sender id with an audience Then Broadcast`() {
        val message = AnnouncementMessageFixture.mock.copy(audience = AnnouncementAudience(minVersionCode = 10L))

        assertEquals(AnnouncementOrigin.Broadcast, AnnouncementOrigin.of(from = "1234567890", message = message))
    }
}
