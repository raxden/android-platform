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
        assertEquals("consent_analytics_default", ConsentRemoteParams.AnalyticsDefault.key)
        assertEquals("true", ConsentRemoteParams.AnalyticsDefault.defaultValue)
        assertEquals("consent_crash_reports_default", ConsentRemoteParams.CrashReportsDefault.key)
        assertEquals("true", ConsentRemoteParams.CrashReportsDefault.defaultValue)
    }

    @Test
    fun `Given all When read Then it holds the seven parameters`() {
        assertEquals(
            listOf(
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
}
