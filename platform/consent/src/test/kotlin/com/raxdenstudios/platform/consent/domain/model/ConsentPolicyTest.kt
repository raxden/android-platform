package com.raxdenstudios.platform.consent.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

internal class ConsentPolicyTest {

    @Test
    fun `Given no arguments When created Then it is the default policy`() {
        val policy = ConsentPolicy()

        assertEquals(ConsentMode.OFF, policy.mode)
        assertEquals(emptySet<String>(), policy.extraCountries)
        assertEquals(1, policy.version)
        assertEquals(1, policy.showOnLaunch)
        assertEquals(ConsentOptions(), policy.options)
    }

    @Test
    fun `Given the default values of Remote Config When the policy is built Then it is the region policy`() {
        val policy = ConsentPolicy.from(
            mode = ConsentRemoteParams.Mode.defaultValue,
            extraCountries = ConsentRemoteParams.ExtraCountries.defaultValue,
            version = ConsentRemoteParams.Version.defaultValue,
            showOnLaunch = ConsentRemoteParams.ShowOnLaunch.defaultValue,
            options = ConsentOptions(),
        )

        assertEquals(ConsentPolicy(mode = ConsentMode.REGION), policy)
    }

    @Test
    fun `Given a mode with capitals and spaces When the policy is built Then the mode is understood`() {
        assertEquals(ConsentMode.EVERYONE, ConsentPolicy.from(" Everyone ", "", 1, 1, ConsentOptions()).mode)
    }

    @Test
    fun `Given an unknown mode When the policy is built Then the mode is REGION`() {
        assertEquals(ConsentMode.REGION, ConsentPolicy.from("sometimes", "", 1, 1, ConsentOptions()).mode)
    }

    @Test
    fun `Given codes with spaces, capitals, an empty item and an unknown code When built Then only BR and CA stay`() {
        val policy = ConsentPolicy.from("region", " br, CA ,,xx", 1, 1, ConsentOptions())

        assertEquals(setOf("BR", "CA"), policy.extraCountries)
    }

    @Test
    fun `Given codes that are not countries When built Then there are no extra countries`() {
        assertEquals(
            emptySet<String>(),
            ConsentPolicy.from("region", "ZZ,001,UTC,E", 1, 1, ConsentOptions()).extraCountries,
        )
        assertEquals(emptySet<String>(), ConsentPolicy.from("region", "   ", 1, 1, ConsentOptions()).extraCountries)
        assertEquals(emptySet<String>(), ConsentPolicy.from("region", ",,,", 1, 1, ConsentOptions()).extraCountries)
    }

    @Test
    fun `Given a repeated code When built Then it is kept once`() {
        assertEquals(setOf("BR"), ConsentPolicy.from("region", "br,BR, Br", 1, 1, ConsentOptions()).extraCountries)
    }

    @Test
    fun `Given codes separated by something else than a comma When built Then they are not understood`() {
        assertEquals(
            emptySet<String>(),
            ConsentPolicy.from("region", "BR;CA BR|CA", 1, 1, ConsentOptions()).extraCountries,
        )
    }

    @Test
    fun `Given a version of zero When built Then it is 1`() {
        assertEquals(1, ConsentPolicy.from("region", "", 0, 1, ConsentOptions()).version)
    }

    @Test
    fun `Given a negative version When built Then it is 1`() {
        assertEquals(1, ConsentPolicy.from("region", "", -7, 1, ConsentOptions()).version)
        assertEquals(1, ConsentPolicy.from("region", "", Long.MIN_VALUE, 1, ConsentOptions()).version)
    }

    @Test
    fun `Given a version in range When built Then it is kept`() {
        assertEquals(1, ConsentPolicy.from("region", "", 1, 1, ConsentOptions()).version)
        assertEquals(42, ConsentPolicy.from("region", "", 42, 1, ConsentOptions()).version)
        assertEquals(
            Int.MAX_VALUE,
            ConsentPolicy.from("region", "", Int.MAX_VALUE.toLong(), 1, ConsentOptions()).version,
        )
    }

    @Test
    fun `Given a huge version When built Then it is Int MAX_VALUE`() {
        assertEquals(
            Int.MAX_VALUE,
            ConsentPolicy.from("region", "", Int.MAX_VALUE.toLong() + 1, 1, ConsentOptions()).version,
        )
        assertEquals(Int.MAX_VALUE, ConsentPolicy.from("region", "", Long.MAX_VALUE, 1, ConsentOptions()).version)
    }

    @Test
    fun `Given the default policy When asked about a country of the law Then it is in the region`() {
        assertTrue(ConsentPolicy().isInRegion("ES"))
        assertTrue(ConsentPolicy().isInRegion("GB"))
    }

    @Test
    fun `Given the default policy When asked about a country outside Then it is not in the region`() {
        assertFalse(ConsentPolicy().isInRegion("US"))
        assertFalse(ConsentPolicy().isInRegion("BR"))
    }

    @Test
    fun `Given an extra country When asked about it Then it is in the region`() {
        val policy = ConsentPolicy(extraCountries = setOf("BR"))

        assertTrue(policy.isInRegion("BR"))
        assertFalse(policy.isInRegion("CA"))
    }

    @Test
    fun `Given extra countries without Spain When asked about Spain Then it stays in the region`() {
        val policy = ConsentPolicy.from("region", "BR,CA", 1, 1, ConsentOptions())

        assertTrue(policy.isInRegion("ES"))
    }

    @Test
    fun `Given extra countries that repeat a country of the law When asked Then nothing is removed`() {
        val policy = ConsentPolicy.from("off", "es,DE", 3, 1, ConsentOptions())

        assertTrue(policy.isInRegion("ES"))
        assertTrue(policy.isInRegion("DE"))
        assertTrue(policy.isInRegion("FR"))
    }

    @Test
    fun `Given a lower case code When asked Then it is not in the region`() {
        assertFalse(ConsentPolicy().isInRegion("es"))
    }

    @Test
    fun `Given a launch of zero or a negative one When built Then it is the first launch`() {
        assertEquals(1, ConsentPolicy.from("region", "", 1, 0, ConsentOptions()).showOnLaunch)
        assertEquals(1, ConsentPolicy.from("region", "", 1, -3, ConsentOptions()).showOnLaunch)
        assertEquals(1, ConsentPolicy.from("region", "", 1, Long.MIN_VALUE, ConsentOptions()).showOnLaunch)
    }

    @Test
    fun `Given a launch in range When built Then it is kept`() {
        assertEquals(1, ConsentPolicy.from("region", "", 1, 1, ConsentOptions()).showOnLaunch)
        assertEquals(3, ConsentPolicy.from("region", "", 1, 3, ConsentOptions()).showOnLaunch)
        assertEquals(
            Int.MAX_VALUE,
            ConsentPolicy.from("region", "", 1, Int.MAX_VALUE.toLong(), ConsentOptions()).showOnLaunch,
        )
    }

    @Test
    fun `Given a huge launch When built Then it is Int MAX_VALUE`() {
        assertEquals(
            Int.MAX_VALUE,
            ConsentPolicy.from("region", "", 1, Int.MAX_VALUE.toLong() + 1, ConsentOptions()).showOnLaunch,
        )
        assertEquals(Int.MAX_VALUE, ConsentPolicy.from("region", "", 1, Long.MAX_VALUE, ConsentOptions()).showOnLaunch)
    }

    @Test
    fun `Given a version and a launch When built Then each one is read on its own`() {
        val policy = ConsentPolicy.from("region", "", version = 7, showOnLaunch = 3, ConsentOptions())

        assertEquals(7, policy.version)
        assertEquals(3, policy.showOnLaunch)
    }

    @Test
    fun `Given options When the policy is built Then it keeps them`() {
        val options = ConsentOptions(canChooseSeparately = false, isAnalyticsOn = false, isCrashReportsOn = true)

        assertEquals(options, ConsentPolicy.from("region", "", 1, 1, options).options)
    }
}
