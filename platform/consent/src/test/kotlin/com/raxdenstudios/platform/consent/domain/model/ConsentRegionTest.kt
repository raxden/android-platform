package com.raxdenstudios.platform.consent.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

internal class ConsentRegionTest {

    @Test
    fun `Given countries of the European Union When asked Then they are in the region`() {
        listOf("ES", "DE", "FR", "IT", "PT", "NL", "PL", "SE", "IE", "GR").forEach { countryCode ->
            assertTrue(countryCode, countryCode in ConsentRegion)
        }
    }

    @Test
    fun `Given territories of the European Union with their own code When asked Then they are in the region`() {
        listOf("AX", "GF", "GP", "MF", "MQ", "RE", "YT").forEach { countryCode ->
            assertTrue(countryCode, countryCode in ConsentRegion)
        }
    }

    @Test
    fun `Given the rest of the European Economic Area, the United Kingdom and Switzerland When asked Then yes`() {
        listOf("CH", "GB", "IS", "LI", "NO").forEach { countryCode ->
            assertTrue(countryCode, countryCode in ConsentRegion)
        }
    }

    @Test
    fun `Given countries outside When asked Then they are not in the region`() {
        listOf("US", "BR", "CA", "AR", "JP", "TR", "RU", "UA").forEach { countryCode ->
            assertFalse(countryCode, countryCode in ConsentRegion)
        }
    }

    @Test
    fun `Given a code that is not upper case or not a country When asked Then it is not in the region`() {
        listOf("es", "Es", "", "001", "ZZ").forEach { countryCode ->
            assertFalse(countryCode, countryCode in ConsentRegion)
        }
    }
}
