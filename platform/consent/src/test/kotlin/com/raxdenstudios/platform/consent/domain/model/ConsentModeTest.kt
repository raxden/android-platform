package com.raxdenstudios.platform.consent.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

internal class ConsentModeTest {

    @Test
    fun `Given the key of each mode When parsed Then it is that mode`() {
        ConsentMode.entries.forEach { mode ->
            assertEquals(mode, ConsentMode.from(mode.key))
        }
    }

    @Test
    fun `Given the three keys When read Then they are the ones of Remote Config`() {
        assertEquals(listOf("region", "everyone", "off"), ConsentMode.entries.map { mode -> mode.key })
    }

    @Test
    fun `Given capitals and outer spaces When parsed Then the mode is found`() {
        assertEquals(ConsentMode.EVERYONE, ConsentMode.from("  EVERYONE "))
        assertEquals(ConsentMode.OFF, ConsentMode.from("Off"))
        assertEquals(ConsentMode.REGION, ConsentMode.from("\tReGiOn\n"))
    }

    @Test
    fun `Given an unknown word When parsed Then it is REGION`() {
        assertEquals(ConsentMode.REGION, ConsentMode.from("nobody"))
        assertEquals(ConsentMode.REGION, ConsentMode.from(""))
        assertEquals(ConsentMode.REGION, ConsentMode.from("   "))
    }

    @Test
    fun `Given spaces inside the word When parsed Then it is not that mode`() {
        assertEquals(ConsentMode.REGION, ConsentMode.from("of f"))
    }
}
