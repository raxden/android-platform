package com.raxdenstudios.platform.consent.ui.consent

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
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
internal class ConsentTrackerImplTest {

    private val firebaseAnalytics: FirebaseAnalytics = mockk(relaxed = true)
    private val tracker = ConsentTrackerImpl(firebaseAnalytics = firebaseAnalytics)

    private fun logged(
        isAnalyticsAllowed: Boolean,
        isCrashReportsAllowed: Boolean,
    ): Bundle {
        val params = slot<Bundle>()

        tracker.answered(isAnalyticsAllowed = isAnalyticsAllowed, isCrashReportsAllowed = isCrashReportsAllowed)

        verify(exactly = 1) { firebaseAnalytics.logEvent("data_consent_answered", capture(params)) }
        return params.captured
    }

    @Test
    fun `Given both allowed When answered Then logs data_consent_answered with both true`() {
        val params = logged(isAnalyticsAllowed = true, isCrashReportsAllowed = true)

        assertEquals("true", params.getString("analytics"))
        assertEquals("true", params.getString("crash_reports"))
    }

    @Test
    fun `Given only crash reports allowed When answered Then analytics is false and crash reports is true`() {
        val params = logged(isAnalyticsAllowed = false, isCrashReportsAllowed = true)

        assertEquals("false", params.getString("analytics"))
        assertEquals("true", params.getString("crash_reports"))
    }

    @Test
    fun `Given nothing allowed When answered Then both are false and there are no other parameters`() {
        val params = logged(isAnalyticsAllowed = false, isCrashReportsAllowed = false)

        assertEquals("false", params.getString("analytics"))
        assertEquals("false", params.getString("crash_reports"))
        assertEquals(setOf("analytics", "crash_reports"), params.keySet())
    }
}
