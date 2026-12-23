package com.raxdenstudios.platform.announcement.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

internal class AnnouncementModelsTest {

    private fun message(
        titles: Map<String, String>,
        bodies: Map<String, String> = titles.mapValues { (_, title) -> "body of $title" },
    ) = AnnouncementMessageFixture.mock.copy(titles = titles, bodies = bodies)

    @Test
    fun `Given a valid id When parsed Then it is kept`() {
        assertEquals(AnnouncementId("new_world_2027-01"), AnnouncementId.of("new_world_2027-01"))
        assertEquals(AnnouncementId("a"), AnnouncementId.of("a"))
    }

    @Test
    fun `Given the longest valid id When parsed Then it is kept`() {
        val id = "a".repeat(AnnouncementId.MAX_LENGTH)

        assertEquals(AnnouncementId(id), AnnouncementId.of(id))
    }

    @Test
    fun `Given an id longer than the maximum When parsed Then it is null`() {
        assertNull(AnnouncementId.of("a".repeat(AnnouncementId.MAX_LENGTH + 1)))
    }

    @Test
    fun `Given a missing or empty id When parsed Then it is null`() {
        assertNull(AnnouncementId.of(null))
        assertNull(AnnouncementId.of(""))
    }

    @Test
    fun `Given an id with forbidden characters When parsed Then it is null`() {
        val forbidden = listOf("has space", "slash/id", "dot.id", "emoji😀", "line\nbreak", "ñandú", " lead", "trail ")

        forbidden.forEach { id ->
            assertNull("'$id' must be rejected", AnnouncementId.of(id))
        }
    }

    @Test
    fun `Given the device language is sent When picking Then its title and body come together`() {
        val text = AnnouncementText.pick(AnnouncementMessageFixture.mock, listOf("es-ES"))

        assertEquals(AnnouncementText("Hay un mundo nuevo", "Te esperan veinte niveles nuevos."), text)
    }

    @Test
    fun `Given the exact tag is sent When picking Then it wins over the plain language`() {
        val message = message(mapOf("pt" to "Portugues", "pt-BR" to "Brasileiro", "en" to "English"))

        assertEquals("Brasileiro", AnnouncementText.pick(message, listOf("pt-BR"))?.title)
    }

    @Test
    fun `Given a regional tag When only the language is sent Then the language is used`() {
        val message = message(mapOf("ca" to "Catala", "en" to "English"))

        assertEquals("Catala", AnnouncementText.pick(message, listOf("ca-ES"))?.title)
    }

    @Test
    fun `Given a plain language When only a regional tag is sent Then the regional one is used`() {
        val message = message(mapOf("pt-BR" to "Brasileiro", "en" to "English"))

        assertEquals("Brasileiro", AnnouncementText.pick(message, listOf("pt"))?.title)
    }

    @Test
    fun `Given tags with another case When picking Then the case is ignored`() {
        val message = message(mapOf("PT-br" to "Brasileiro", "en" to "English"))

        assertEquals("Brasileiro", AnnouncementText.pick(message, listOf("pt-BR"))?.title)
    }

    @Test
    fun `Given a legacy underscore tag When picking Then the language still matches`() {
        val message = message(mapOf("pt_BR" to "Brasileiro", "en" to "English"))

        assertEquals("Brasileiro", AnnouncementText.pick(message, listOf("pt-PT"))?.title)
    }

    @Test
    fun `Given several device languages When the first is not sent Then the next one is used before English`() {
        val message = message(mapOf("de" to "Deutsch", "en" to "English"))

        assertEquals("Deutsch", AnnouncementText.pick(message, listOf("fr-FR", "de-DE"))?.title)
    }

    @Test
    fun `Given no device language is sent When picking Then English is used`() {
        val message = message(mapOf("de" to "Deutsch", "en" to "English"))

        assertEquals("English", AnnouncementText.pick(message, listOf("fr-FR"))?.title)
        assertEquals("English", AnnouncementText.pick(message, emptyList())?.title)
    }

    @Test
    fun `Given neither the device language nor English When picking Then it is null`() {
        val message = message(mapOf("de" to "Deutsch"))

        assertNull(AnnouncementText.pick(message, listOf("fr-FR")))
    }

    @Test
    fun `Given a title without body in the device language When picking Then title and body never mix languages`() {
        val message = AnnouncementMessageFixture.mock.copy(
            titles = mapOf("es" to "Titulo", "en" to "Title"),
            bodies = mapOf("en" to "Body"),
        )

        assertEquals(AnnouncementText("Title", "Body"), AnnouncementText.pick(message, listOf("es-ES")))
    }

    @Test
    fun `Given a body without title in English and the device language When picking Then it is null`() {
        val message = AnnouncementMessageFixture.mock.copy(
            titles = mapOf("de" to "Titel"),
            bodies = mapOf("en" to "Body"),
        )

        assertNull(AnnouncementText.pick(message, listOf("es")))
    }

    @Test
    fun `Given a legacy in tag on the device When picking Then the id text is used`() {
        val message = message(mapOf("id" to "Indonesia", "en" to "English"))

        assertEquals("Indonesia", AnnouncementText.pick(message, listOf("in-ID"))?.title)
    }

    @Test
    fun `Given he text When the device has iw-IL Then the he text is used`() {
        val message = message(mapOf("he" to "Ivrit", "en" to "English"))

        assertEquals("Ivrit", AnnouncementText.pick(message, listOf("iw-IL"))?.title)
    }

    @Test
    fun `Given a valid target id When parsed Then it is kept`() {
        assertEquals(AnnouncementTargetId("station:12.a_b-c"), AnnouncementTargetId.of("station:12.a_b-c"))
        assertEquals(AnnouncementTargetId("a"), AnnouncementTargetId.of("a"))
        val longest = "a".repeat(AnnouncementTargetId.MAX_LENGTH)
        assertEquals(AnnouncementTargetId(longest), AnnouncementTargetId.of(longest))
    }

    @Test
    fun `Given a target id of 101 chars or with a slash When parsed Then it is null`() {
        assertNull(AnnouncementTargetId.of("a".repeat(AnnouncementTargetId.MAX_LENGTH + 1)))
        assertNull(AnnouncementTargetId.of("has/slash"))
        assertNull(AnnouncementTargetId.of(null))
        assertNull(AnnouncementTargetId.of(""))
        assertNull(AnnouncementTargetId.of("has space"))
    }
}
