package com.raxdenstudios.platform.announcement.service

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementSkipReason
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class AnnouncementTrackerImplTest {

    private val firebaseAnalytics: FirebaseAnalytics = mockk(relaxed = true)

    private val tracker = AnnouncementTrackerImpl(firebaseAnalytics)

    private val id = AnnouncementId("new_world_2027_01")

    private fun capture(
        name: String,
        action: () -> Unit,
    ): Bundle {
        val bundle = slot<Bundle>()
        action()
        verify(exactly = 1) { firebaseAnalytics.logEvent(name, capture(bundle)) }
        return bundle.captured
    }

    @Test
    fun `Given a campaign id When received Then it logs notification_message_received with type and campaign`() {
        val bundle = capture("notification_message_received") { tracker.received(id) }

        assertEquals("announcement", bundle.getString("type"))
        assertEquals("new_world_2027_01", bundle.getString("campaign_id"))
        assertEquals(setOf("type", "campaign_id"), bundle.keySet())
    }

    @Test
    fun `Given no campaign id When received Then the campaign is unknown`() {
        val bundle = capture("notification_message_received") { tracker.received(null) }

        assertEquals("unknown", bundle.getString("campaign_id"))
    }

    @Test
    fun `Given a campaign id When shown Then it logs notification_shown with type, tier_days zero and campaign`() {
        val bundle = capture("notification_shown") { tracker.shown(id) }

        assertEquals("announcement", bundle.getString("type"))
        assertEquals(0L, bundle.getLong("tier_days", -1L))
        assertEquals("new_world_2027_01", bundle.getString("campaign_id"))
        assertEquals(setOf("type", "tier_days", "campaign_id"), bundle.keySet())
    }

    @Test
    fun `Given a campaign id and a reason When skipped Then it logs notification_skipped with the reason key`() {
        val bundle = capture("notification_skipped") { tracker.skipped(id, AnnouncementSkipReason.TurnedOff) }

        assertEquals("announcement", bundle.getString("type"))
        assertEquals("new_world_2027_01", bundle.getString("campaign_id"))
        assertEquals("turned_off", bundle.getString("reason"))
        assertEquals(setOf("type", "campaign_id", "reason"), bundle.keySet())
    }

    @Test
    fun `Given no campaign id When skipped Then the campaign is unknown`() {
        val bundle = capture("notification_skipped") { tracker.skipped(null, AnnouncementSkipReason.InvalidPayload) }

        assertEquals("unknown", bundle.getString("campaign_id"))
        assertEquals("invalid_payload", bundle.getString("reason"))
    }

    @Test
    fun `Given every skip reason When skipped Then the reason param is its key`() {
        val bundles = mutableListOf<Bundle>()
        AnnouncementSkipReason.entries.forEach { reason -> tracker.skipped(id, reason) }

        verify(exactly = AnnouncementSkipReason.entries.size) {
            firebaseAnalytics.logEvent("notification_skipped", capture(bundles))
        }
        assertEquals(AnnouncementSkipReason.entries.map { it.key }, bundles.map { it.getString("reason") })
    }

    @Test
    fun `Given a received event When logged Then there is no reason param`() {
        val bundle = capture("notification_message_received") { tracker.received(id) }

        assertNull(bundle.getString("reason"))
    }
}
