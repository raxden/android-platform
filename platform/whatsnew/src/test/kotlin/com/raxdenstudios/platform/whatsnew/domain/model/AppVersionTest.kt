package com.raxdenstudios.platform.whatsnew.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal class AppVersionTest {

    @Test
    fun `Given a version with a suffix When parse Then the suffix is ignored`() {
        assertEquals(AppVersion(1, 16, 0), AppVersion.parse("1.16.0-debug"))
    }

    @Test
    fun `Given a plain version When parse Then returns its numbers`() {
        assertEquals(AppVersion(1, 16, 0), AppVersion.parse("1.16.0"))
    }

    @Test
    fun `Given a version with spaces around When parse Then it is trimmed`() {
        assertEquals(AppVersion(1, 16, 0), AppVersion.parse(" 1.16.0 "))
    }

    @Test
    fun `Given a version with two numbers When parse Then returns null`() {
        assertNull(AppVersion.parse("1.16"))
    }

    @Test
    fun `Given a version with a v prefix When parse Then returns null`() {
        assertNull(AppVersion.parse("v1.16.0"))
    }

    @Test
    fun `Given a number that overflows Int When parse Then returns null`() {
        assertNull(AppVersion.parse("99999999999.0.0"))
    }

    @Test
    fun `Given 1_10_0 and 1_9_9 When compared Then 1_10_0 is greater`() {
        assertTrue(AppVersion(1, 10, 0) > AppVersion(1, 9, 9))
    }

    @Test
    fun `Given ZERO When compared with any real version Then it is lower`() {
        assertTrue(AppVersion.ZERO < AppVersion(0, 0, 1))
    }
}
