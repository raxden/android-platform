package com.raxdenstudios.platform.announcement.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

internal class AnnouncementOriginTest {

    @Test
    fun `Given from is a topic Then Broadcast`() {
        val origin = AnnouncementOrigin.of(from = "/topics/radio_news", message = AnnouncementMessageFixture.mock)

        assertEquals(AnnouncementOrigin.Broadcast, origin)
    }

    @Test
    fun `Given a token sender id Then Direct`() {
        val origin = AnnouncementOrigin.of(from = "1234567890", message = AnnouncementMessageFixture.mock)

        assertEquals(AnnouncementOrigin.Direct, origin)
    }

    @Test
    fun `Given a condition send without direct Then Broadcast`() {
        // From as observed on device is still to be proven; until then a condition send is assumed to have no from.
        val origin = AnnouncementOrigin.of(from = null, message = AnnouncementMessageFixture.mock)

        assertEquals(AnnouncementOrigin.Broadcast, origin)
    }

    @Test
    fun `Given a missing from and direct true Then Direct`() {
        val message = AnnouncementMessageFixture.mock.copy(isDirectRequested = true)

        assertEquals(AnnouncementOrigin.Direct, AnnouncementOrigin.of(from = null, message = message))
    }

    @Test
    fun `Given a topic from and direct true Then Direct`() {
        val message = AnnouncementMessageFixture.mock.copy(isDirectRequested = true)

        assertEquals(AnnouncementOrigin.Direct, AnnouncementOrigin.of(from = "/topics/radio_news", message = message))
    }

    @Test
    fun `Given direct true with an audience Then Broadcast`() {
        val message = AnnouncementMessageFixture.mock.copy(
            isDirectRequested = true,
            audience = AnnouncementAudience(languages = listOf("es")),
        )

        assertEquals(AnnouncementOrigin.Broadcast, AnnouncementOrigin.of(from = null, message = message))
    }

    @Test
    fun `Given a token sender id with an audience Then Broadcast`() {
        val message = AnnouncementMessageFixture.mock.copy(audience = AnnouncementAudience(minVersionCode = 10L))

        assertEquals(AnnouncementOrigin.Broadcast, AnnouncementOrigin.of(from = "1234567890", message = message))
    }
}
