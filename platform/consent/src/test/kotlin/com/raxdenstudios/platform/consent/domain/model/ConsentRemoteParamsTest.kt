package com.raxdenstudios.platform.consent.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

internal class ConsentRemoteParamsTest {

    @Test
    fun `Given the parameters When read Then the keys and defaults are the ones of the contract`() {
        assertEquals("consent_mode", ConsentRemoteParams.Mode.key)
        assertEquals("region", ConsentRemoteParams.Mode.defaultValue)
        assertEquals("consent_extra_countries", ConsentRemoteParams.ExtraCountries.key)
        assertEquals("", ConsentRemoteParams.ExtraCountries.defaultValue)
        assertEquals("consent_version", ConsentRemoteParams.Version.key)
        assertEquals(1L, ConsentRemoteParams.Version.defaultValue)
        assertEquals("consent_show_on_launch", ConsentRemoteParams.ShowOnLaunch.key)
        assertEquals(1L, ConsentRemoteParams.ShowOnLaunch.defaultValue)
        assertEquals("consent_choose_separately", ConsentRemoteParams.ChooseSeparately.key)
        assertEquals("true", ConsentRemoteParams.ChooseSeparately.defaultValue)
        assertEquals("consent_screen_enabled", ConsentRemoteParams.ScreenEnabled.key)
        assertEquals("false", ConsentRemoteParams.ScreenEnabled.defaultValue)
        assertEquals("consent_analytics_default", ConsentRemoteParams.AnalyticsDefault.key)
        assertEquals("true", ConsentRemoteParams.AnalyticsDefault.defaultValue)
        assertEquals("consent_crash_reports_default", ConsentRemoteParams.CrashReportsDefault.key)
        assertEquals("true", ConsentRemoteParams.CrashReportsDefault.defaultValue)
    }

    @Test
    fun `Given all When read Then it holds the eight parameters`() {
        assertEquals(
            listOf(
                ConsentRemoteParams.ScreenEnabled,
                ConsentRemoteParams.Mode,
                ConsentRemoteParams.ExtraCountries,
                ConsentRemoteParams.Version,
                ConsentRemoteParams.ShowOnLaunch,
                ConsentRemoteParams.ChooseSeparately,
                ConsentRemoteParams.AnalyticsDefault,
                ConsentRemoteParams.CrashReportsDefault,
            ),
            ConsentRemoteParams.all,
        )
    }

    @Test
    fun `Given text of a boolean When read Then false is false and true is true`() {
        listOf(true, false).forEach { default ->
            assertEquals(false, "false".toRemoteBoolean(default))
            assertEquals(false, " FALSE ".toRemoteBoolean(default))
            assertEquals(true, "true".toRemoteBoolean(default))
            assertEquals(true, " True ".toRemoteBoolean(default))
        }
    }

    @Test
    fun `Given unknown text When read Then it is the default`() {
        listOf("", "  ", "no", "0", "off").forEach { text ->
            assertEquals(text, true, text.toRemoteBoolean(default = true))
            assertEquals(text, false, text.toRemoteBoolean(default = false))
        }
    }

    @Test
    fun `Given the screen parameter When read Then it is off by default`() {
        assertEquals("false", ConsentRemoteParams.ScreenEnabled.defaultValue)
    }
}
