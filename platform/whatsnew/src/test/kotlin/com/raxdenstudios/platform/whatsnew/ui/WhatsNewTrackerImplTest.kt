package com.raxdenstudios.platform.whatsnew.ui

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.raxdenstudios.platform.whatsnew.ui.sheet.WhatsNewCloseMethod
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class WhatsNewTrackerImplTest {

    private val firebaseAnalytics: FirebaseAnalytics = mockk(relaxed = true)
    private val tracker = WhatsNewTrackerImpl(firebaseAnalytics = firebaseAnalytics)

    private fun loggedClosed(
        method: WhatsNewCloseMethod,
    ): Bundle {
        val params = slot<Bundle>()

        tracker.closed(version = "1.16.0", method = method)

        verify(exactly = 1) { firebaseAnalytics.logEvent("whatsnew_closed", capture(params)) }
        return params.captured
    }

    @Test
    fun `Given a version When shown Then logs whatsnew_shown with only the version`() {
        val params = slot<Bundle>()

        tracker.shown(version = "1.16.0")

        verify(exactly = 1) { firebaseAnalytics.logEvent("whatsnew_shown", capture(params)) }
        assertEquals("1.16.0", params.captured.getString("version"))
        assertEquals(setOf("version"), params.captured.keySet())
    }

    @Test
    fun `Given a swipe When closed Then logs whatsnew_closed with method swipe`() {
        val params = loggedClosed(WhatsNewCloseMethod.SWIPE)

        assertEquals("1.16.0", params.getString("version"))
        assertEquals("swipe", params.getString("method"))
        assertEquals(setOf("version", "method"), params.keySet())
    }

    @Test
    fun `Given the button When closed Then logs whatsnew_closed with method button`() {
        assertEquals("button", loggedClosed(WhatsNewCloseMethod.BUTTON).getString("method"))
    }

    @Test
    fun `Given back When closed Then logs whatsnew_closed with method back`() {
        assertEquals("back", loggedClosed(WhatsNewCloseMethod.BACK).getString("method"))
    }
}
