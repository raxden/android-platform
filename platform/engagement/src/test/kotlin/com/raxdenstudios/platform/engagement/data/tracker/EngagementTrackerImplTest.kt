package com.raxdenstudios.platform.engagement.data.tracker

import android.os.Bundle
import com.google.common.truth.Truth.assertThat
import com.google.firebase.analytics.FirebaseAnalytics
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test

internal class EngagementTrackerImplTest {

    private val params = mutableMapOf<String, Any>()
    private val firebaseAnalytics: FirebaseAnalytics = mockk {
        every { logEvent(any(), any()) } just Runs
    }
    private val tracker = EngagementTrackerImpl(firebaseAnalytics)

    /**
     * [Bundle] is an android.jar stub in local unit tests, so the constructor mock records the
     * params written by `ParametersBuilder` and lets them be asserted per event.
     */
    @Before
    fun setUp() {
        mockkConstructor(Bundle::class)
        every { anyConstructed<Bundle>().putString(any(), any()) } answers {
            params[firstArg<String>()] = secondArg<String>()
        }
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `Given an origin When shareDeferred Then logs engagement_share_deferred with the origin`() {
        tracker.shareDeferred("app_opened")

        verify { firebaseAnalytics.logEvent("engagement_share_deferred", any()) }
        assertThat(params).containsExactly("origin", "app_opened")
    }
}
