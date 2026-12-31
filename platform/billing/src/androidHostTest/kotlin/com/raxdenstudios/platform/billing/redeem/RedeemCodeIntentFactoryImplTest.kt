package com.raxdenstudios.platform.billing.redeem

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Runs on Robolectric so the intent and its [android.net.Uri] are real. */
@RunWith(RobolectricTestRunner::class)
internal class RedeemCodeIntentFactoryImplTest {

    private val factory = RedeemCodeIntentFactoryImpl()

    @Test
    fun `Given no code When the intent is built Then it views the Google Play redeem page with no code`() {
        val intent = factory.build()

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://play.google.com/redeem", intent.data.toString())
    }

    @Test
    fun `Given a blank code When the intent is built Then the link has no code parameter`() {
        val intent = factory.build(code = "  ")

        assertEquals("https://play.google.com/redeem", intent.data.toString())
    }

    @Test
    fun `Given a code When the intent is built Then the code is typed in and encoded`() {
        val intent = factory.build(code = "AB CD&12")

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("AB CD&12", intent.data?.getQueryParameter("code"))
        assertEquals("https://play.google.com/redeem?code=AB%20CD%2612", intent.data.toString())
    }
}
