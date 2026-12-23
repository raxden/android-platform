package com.raxdenstudios.platform.announcement.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

internal class AnnouncementAudienceTest {

    private fun languages(
        vararg tags: String,
    ) = AnnouncementAudience(languages = tags.toList())

    @Test
    fun `Given the Everyone audience When asking its parts Then it has no filter`() {
        assertEquals(AnnouncementAudience(null, null, null), AnnouncementAudience.Everyone)
    }

    @Test
    fun `Given the Everyone audience When matching any device Then it matches`() {
        assertTrue(AnnouncementAudience.Everyone.matches("es-ES", 1L))
        assertTrue(AnnouncementAudience.Everyone.matches(null, 0L))
        assertTrue(AnnouncementAudience.Everyone.matches("xx", Long.MAX_VALUE))
    }

    @Test
    fun `Given a language without region When the device has a region of it Then it matches`() {
        val audience = languages("pt")

        assertTrue(audience.matches("pt-BR", 1L))
        assertTrue(audience.matches("pt-PT", 1L))
    }

    @Test
    fun `Given a language without region When the device has the bare language Then it matches`() {
        assertTrue(languages("pt").matches("pt", 1L))
    }

    @Test
    fun `Given a language without region When the device has another language Then it does not match`() {
        assertFalse(languages("pt").matches("es-ES", 1L))
        assertFalse(languages("pt").matches("en", 1L))
    }

    @Test
    fun `Given a language that only starts like the device one When matching Then it does not match`() {
        assertFalse(languages("p").matches("pt-BR", 1L))
        assertFalse(languages("pt").matches("pta", 1L))
    }

    @Test
    fun `Given a language with region When the device has that exact tag Then it matches`() {
        assertTrue(languages("pt-BR").matches("pt-BR", 1L))
    }

    @Test
    fun `Given a language with region When the device has another region Then it does not match`() {
        assertFalse(languages("pt-BR").matches("pt-PT", 1L))
    }

    @Test
    fun `Given a language with region When the device has the bare language Then it does not match`() {
        assertFalse(languages("pt-BR").matches("pt", 1L))
    }

    @Test
    fun `Given a language with region When the device has the region of another language Then it does not match`() {
        assertFalse(languages("pt-BR").matches("es-BR", 1L))
    }

    @Test
    fun `Given tags in another case When matching Then case is ignored`() {
        assertTrue(languages("PT-br").matches("pt-BR", 1L))
        assertTrue(languages("pt-BR").matches("PT-br", 1L))
        assertTrue(languages("ES").matches("es-es", 1L))
    }

    @Test
    fun `Given an underscore in the tag When matching Then it equals a hyphen`() {
        assertTrue(languages("pt_BR").matches("pt-BR", 1L))
        assertTrue(languages("pt-BR").matches("pt_BR", 1L))
        assertTrue(languages("pt").matches("pt_PT", 1L))
        assertFalse(languages("pt_BR").matches("pt-PT", 1L))
    }

    @Test
    fun `Given several languages When the device matches one of them Then it matches`() {
        val audience = languages("es", "pt-BR")

        assertTrue(audience.matches("es-MX", 1L))
        assertTrue(audience.matches("pt-BR", 1L))
        assertFalse(audience.matches("pt-PT", 1L))
        assertFalse(audience.matches("en-GB", 1L))
    }

    @Test
    fun `Given a language filter When the device has no language Then it does not match`() {
        assertFalse(languages("es").matches(null, 1L))
    }

    @Test
    fun `Given only a language filter When matching Then the version code does not matter`() {
        assertTrue(languages("es").matches("es-ES", 0L))
        assertTrue(languages("es").matches("es-ES", Long.MAX_VALUE))
    }

    @Test
    fun `Given a minimum version When the device has exactly it Then it matches`() {
        assertTrue(AnnouncementAudience(minVersionCode = 100L).matches(null, 100L))
    }

    @Test
    fun `Given a minimum version When the device is one below Then it does not match`() {
        assertFalse(AnnouncementAudience(minVersionCode = 100L).matches(null, 99L))
    }

    @Test
    fun `Given a minimum version When the device is above Then it matches`() {
        assertTrue(AnnouncementAudience(minVersionCode = 100L).matches(null, 101L))
    }

    @Test
    fun `Given a maximum version When the device has exactly it Then it matches`() {
        assertTrue(AnnouncementAudience(maxVersionCode = 100L).matches(null, 100L))
    }

    @Test
    fun `Given a maximum version When the device is one above Then it does not match`() {
        assertFalse(AnnouncementAudience(maxVersionCode = 100L).matches(null, 101L))
    }

    @Test
    fun `Given a maximum version When the device is below Then it matches`() {
        assertTrue(AnnouncementAudience(maxVersionCode = 100L).matches(null, 99L))
    }

    @Test
    fun `Given a version range When the device is inside, on an edge or outside Then only the first two match`() {
        val audience = AnnouncementAudience(minVersionCode = 100L, maxVersionCode = 200L)

        assertTrue(audience.matches(null, 150L))
        assertTrue(audience.matches(null, 100L))
        assertTrue(audience.matches(null, 200L))
        assertFalse(audience.matches(null, 99L))
        assertFalse(audience.matches(null, 201L))
    }

    @Test
    fun `Given a range of one version When the device has it Then it matches only that version`() {
        val audience = AnnouncementAudience(minVersionCode = 100L, maxVersionCode = 100L)

        assertTrue(audience.matches(null, 100L))
        assertFalse(audience.matches(null, 99L))
        assertFalse(audience.matches(null, 101L))
    }

    @Test
    fun `Given a language and a version range When the device matches only one part Then it does not match`() {
        val audience = AnnouncementAudience(languages = listOf("es"), minVersionCode = 100L, maxVersionCode = 200L)

        assertTrue(audience.matches("es-ES", 150L))
        assertFalse(audience.matches("en-GB", 150L))
        assertFalse(audience.matches("es-ES", 99L))
        assertFalse(audience.matches("es-ES", 201L))
        assertFalse(audience.matches(null, 150L))
    }

    @Test
    fun `Given an unreadable version and only a minimum When matching Then it does not match`() {
        assertFalse(AnnouncementAudience(minVersionCode = 100L).matches(null, null))
    }

    @Test
    fun `Given an unreadable version and only a maximum When matching Then it does not match`() {
        assertFalse(AnnouncementAudience(maxVersionCode = 100L).matches(null, null))
    }

    @Test
    fun `Given an unreadable version and both bounds When matching Then it does not match`() {
        assertFalse(AnnouncementAudience(minVersionCode = 100L, maxVersionCode = 200L).matches(null, null))
    }

    @Test
    fun `Given an unreadable version and no bounds When matching Then it matches`() {
        assertTrue(AnnouncementAudience.Everyone.matches("es-ES", null))
        assertTrue(languages("es").matches("es-ES", null))
    }

    @Test
    fun `Given an unreadable version and a language bounded audience with a version bound When matching Then no`() {
        val audience = AnnouncementAudience(languages = listOf("es"), minVersionCode = 1L)

        assertFalse(audience.matches("es-ES", null))
    }

    @Test
    fun `Given an id audience When the device has in Then it matches`() {
        assertTrue(languages("id").matches("in-ID", 1L))
        assertTrue(languages("in").matches("id", 1L))
        assertTrue(languages("he").matches("iw", 1L))
        assertFalse(languages("id").matches("es", 1L))
    }
}
