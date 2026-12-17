package com.raxdenstudios.platform.consent.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

internal class ConsentOptionsTest {

    @Test
    fun `Given no arguments When created Then everything is on`() {
        assertEquals(
            ConsentOptions(canChooseSeparately = true, isAnalyticsOn = true, isCrashReportsOn = true),
            ConsentOptions(),
        )
    }

    @Test
    fun `Given the defaults of Remote Config When built Then everything is on`() {
        val options = ConsentOptions.from(
            chooseSeparately = ConsentRemoteParams.ChooseSeparately.defaultValue,
            analyticsDefault = ConsentRemoteParams.AnalyticsDefault.defaultValue,
            crashReportsDefault = ConsentRemoteParams.CrashReportsDefault.defaultValue,
        )

        assertEquals(ConsentOptions(), options)
    }

    @Test
    fun `Given false for one option When built Then only that one is off`() {
        assertEquals(
            ConsentOptions(canChooseSeparately = false),
            ConsentOptions.from(chooseSeparately = "false", analyticsDefault = "true", crashReportsDefault = "true"),
        )
        assertEquals(
            ConsentOptions(isAnalyticsOn = false),
            ConsentOptions.from(chooseSeparately = "true", analyticsDefault = "false", crashReportsDefault = "true"),
        )
        assertEquals(
            ConsentOptions(isCrashReportsOn = false),
            ConsentOptions.from(chooseSeparately = "true", analyticsDefault = "true", crashReportsDefault = "false"),
        )
    }

    @Test
    fun `Given false with capitals and spaces When built Then the options are off`() {
        val options = ConsentOptions.from(" FALSE ", "False", "\tfalse\n")

        assertEquals(
            ConsentOptions(canChooseSeparately = false, isAnalyticsOn = false, isCrashReportsOn = false),
            options,
        )
    }

    @Test
    fun `Given true with capitals and spaces When built Then the options are on`() {
        assertEquals(ConsentOptions(), ConsentOptions.from(" TRUE ", "True", " true"))
    }

    @Test
    fun `Given unknown or empty text When built Then the options are on`() {
        listOf("", "   ", "no", "0", "off", "maybe").forEach { text ->
            assertEquals(text, ConsentOptions(), ConsentOptions.from(text, text, text))
        }
    }
}
