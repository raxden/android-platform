package com.raxdenstudios.platform.announcement.domain.rules

import com.raxdenstudios.platform.announcement.domain.model.AnnouncementAudience
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementCheck
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementDecision
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementMessage
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementMessageFixture
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementOrigin
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementSkipReason
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

internal class AnnouncementRulesTest {

    private val today = LocalDate.of(2027, 1, 15)
    private val midday = LocalDateTime.of(today, LocalTime.NOON)

    private fun check(
        message: AnnouncementMessage = AnnouncementMessageFixture.mock,
        origin: AnnouncementOrigin = AnnouncementOrigin.Broadcast,
        languageTags: List<String> = listOf("es-ES"),
        appVersionCode: Long? = 1L,
        isRemotelyEnabled: Boolean = true,
        isUserEnabled: Boolean = true,
        now: LocalDateTime = midday,
        lastBroadcastDay: LocalDate? = null,
        shownIds: List<AnnouncementId> = emptyList(),
    ) = AnnouncementCheck(
        message = message,
        origin = origin,
        languageTags = languageTags,
        appVersionCode = appVersionCode,
        isRemotelyEnabled = isRemotelyEnabled,
        isUserEnabled = isUserEnabled,
        now = now,
        lastBroadcastDay = lastBroadcastDay,
        shownIds = shownIds,
    )

    private fun at(
        hour: Int,
        minute: Int = 0,
    ) = LocalDateTime.of(today, LocalTime.of(hour, minute))

    private fun skip(
        reason: AnnouncementSkipReason,
    ) = AnnouncementDecision.Skip(reason)

    @Test
    fun `Given a quiet midday When an announcement arrives Then it shows in the device language`() {
        val decision = AnnouncementRules.decide(check())

        assertEquals(
            AnnouncementDecision.Show(AnnouncementText("Hay un mundo nuevo", "Te esperan veinte niveles nuevos.")),
            decision,
        )
    }

    @Test
    fun `Given the device language is not sent When an announcement arrives Then it shows in English`() {
        val decision = AnnouncementRules.decide(check(languageTags = listOf("fr-FR")))

        val text = (decision as AnnouncementDecision.Show).text
        assertEquals("A new world is open", text.title)
        assertEquals("Twenty new levels are waiting.", text.body)
    }

    @Test
    fun `Given the remote kill switch is off When an announcement arrives Then it skips as DisabledRemotely`() {
        val decision = AnnouncementRules.decide(check(isRemotelyEnabled = false))

        assertEquals(skip(AnnouncementSkipReason.DisabledRemotely), decision)
    }

    @Test
    fun `Given the kill switch is off and the player turned it off too When decided Then the kill switch wins`() {
        val decision = AnnouncementRules.decide(
            check(isRemotelyEnabled = false, isUserEnabled = false),
        )

        assertEquals(skip(AnnouncementSkipReason.DisabledRemotely), decision)
    }

    @Test
    fun `Given the player turned announcements off When an announcement arrives Then it skips as TurnedOff`() {
        val decision = AnnouncementRules.decide(check(isUserEnabled = false))

        assertEquals(skip(AnnouncementSkipReason.TurnedOff), decision)
    }

    private val spanishOnly = AnnouncementMessageFixture.mock.copy(
        audience = AnnouncementAudience(languages = listOf("es")),
    )
    private val noText = AnnouncementMessageFixture.mock.copy(titles = emptyMap(), bodies = emptyMap())

    @Test
    fun `Given the device is in the audience When an announcement arrives Then it shows`() {
        val decision = AnnouncementRules.decide(check(message = spanishOnly, languageTags = listOf("es-MX")))

        assertTrue(decision is AnnouncementDecision.Show)
    }

    @Test
    fun `Given the first device language is not in the audience When decided Then it skips as NotInAudience`() {
        val decision = AnnouncementRules.decide(check(message = spanishOnly, languageTags = listOf("en-GB")))

        assertEquals(skip(AnnouncementSkipReason.NotInAudience), decision)
    }

    @Test
    fun `Given only a later device language is in the audience When decided Then it skips as NotInAudience`() {
        val decision = AnnouncementRules.decide(check(message = spanishOnly, languageTags = listOf("en-GB", "es-ES")))

        assertEquals(skip(AnnouncementSkipReason.NotInAudience), decision)
    }

    @Test
    fun `Given a language filter and no device language When decided Then it skips as NotInAudience`() {
        val decision = AnnouncementRules.decide(check(message = spanishOnly, languageTags = emptyList()))

        assertEquals(skip(AnnouncementSkipReason.NotInAudience), decision)
    }

    @Test
    fun `Given no language filter and no device language When decided Then it shows`() {
        val decision = AnnouncementRules.decide(check(languageTags = emptyList()))

        assertTrue(decision is AnnouncementDecision.Show)
    }

    @Test
    fun `Given an app version below the minimum When decided Then it skips as NotInAudience`() {
        val message = AnnouncementMessageFixture.mock.copy(audience = AnnouncementAudience(minVersionCode = 100L))

        assertEquals(
            skip(AnnouncementSkipReason.NotInAudience),
            AnnouncementRules.decide(check(message = message, appVersionCode = 99L)),
        )
    }

    @Test
    fun `Given an app version equal to the minimum When decided Then it shows`() {
        val message = AnnouncementMessageFixture.mock.copy(audience = AnnouncementAudience(minVersionCode = 100L))

        val decision = AnnouncementRules.decide(check(message = message, appVersionCode = 100L))

        assertTrue(decision is AnnouncementDecision.Show)
    }

    @Test
    fun `Given an app version above the maximum When decided Then it skips as NotInAudience`() {
        val message = AnnouncementMessageFixture.mock.copy(audience = AnnouncementAudience(maxVersionCode = 100L))

        assertEquals(
            skip(AnnouncementSkipReason.NotInAudience),
            AnnouncementRules.decide(check(message = message, appVersionCode = 101L)),
        )
    }

    @Test
    fun `Given an app version equal to the maximum When decided Then it shows`() {
        val message = AnnouncementMessageFixture.mock.copy(audience = AnnouncementAudience(maxVersionCode = 100L))

        val decision = AnnouncementRules.decide(check(message = message, appVersionCode = 100L))

        assertTrue(decision is AnnouncementDecision.Show)
    }

    @Test
    fun `Given the kill switch is off and the device is not in the audience When decided Then the switch wins`() {
        val decision = AnnouncementRules.decide(
            check(message = spanishOnly, languageTags = listOf("en-GB"), isRemotelyEnabled = false),
        )

        assertEquals(skip(AnnouncementSkipReason.DisabledRemotely), decision)
    }

    @Test
    fun `Given the player turned it off and the device is not in the audience When decided Then TurnedOff wins`() {
        val decision = AnnouncementRules.decide(
            check(
                message = spanishOnly,
                languageTags = listOf("en-GB"),
                isUserEnabled = false,
            ),
        )

        assertEquals(skip(AnnouncementSkipReason.TurnedOff), decision)
    }

    @Test
    fun `Given a device out of the audience and a message without text When decided Then the audience is first`() {
        val message = noText.copy(audience = AnnouncementAudience(languages = listOf("es")))

        assertEquals(
            skip(AnnouncementSkipReason.NotInAudience),
            AnnouncementRules.decide(check(message = message, languageTags = listOf("en-GB"))),
        )
    }

    @Test
    fun `Given a device in the audience and a message without text When decided Then it skips as MissingText`() {
        val message = noText.copy(audience = AnnouncementAudience(languages = listOf("es")))

        assertEquals(
            skip(AnnouncementSkipReason.MissingText),
            AnnouncementRules.decide(check(message = message, languageTags = listOf("es-ES"))),
        )
    }

    @Test
    fun `Given a device out of the audience at night When decided Then the audience is checked before the window`() {
        val decision = AnnouncementRules.decide(
            check(
                message = spanishOnly,
                languageTags = listOf("en-GB"),
                now = at(3, 0),
            ),
        )

        assertEquals(skip(AnnouncementSkipReason.NotInAudience), decision)
    }

    @Test
    fun `Given a device out of the audience and a broadcast shown today When decided Then the audience is first`() {
        val lastDay = today

        val decision = AnnouncementRules.decide(
            check(message = spanishOnly, languageTags = listOf("en-GB"), lastBroadcastDay = lastDay),
        )

        assertEquals(skip(AnnouncementSkipReason.NotInAudience), decision)
    }

    @Test
    fun `Given a message without any text When an announcement arrives Then it skips as MissingText`() {
        val message = AnnouncementMessageFixture.mock.copy(titles = emptyMap(), bodies = emptyMap())

        assertEquals(skip(AnnouncementSkipReason.MissingText), AnnouncementRules.decide(check(message = message)))
    }

    @Test
    fun `Given a body only in another language When decided Then it skips as MissingText`() {
        val message = AnnouncementMessageFixture.mock.copy(
            titles = mapOf("en" to "Title", "es" to "Titulo"),
            bodies = mapOf("de" to "Text"),
        )

        assertEquals(skip(AnnouncementSkipReason.MissingText), AnnouncementRules.decide(check(message = message)))
    }

    @Test
    fun `Given an off switch and a missing text When decided Then the switch is checked first`() {
        val message = AnnouncementMessageFixture.mock.copy(titles = emptyMap(), bodies = emptyMap())

        assertEquals(
            skip(AnnouncementSkipReason.DisabledRemotely),
            AnnouncementRules.decide(check(message = message, isRemotelyEnabled = false)),
        )
    }

    @Test
    fun `Given a missing text outside the window When decided Then the missing text is reported first`() {
        val message = AnnouncementMessageFixture.mock.copy(titles = emptyMap(), bodies = emptyMap())

        assertEquals(
            skip(AnnouncementSkipReason.MissingText),
            AnnouncementRules.decide(check(message = message, now = at(3, 0))),
        )
    }

    @Test
    fun `Given the first minute of the window When an announcement arrives Then it shows`() {
        val decision = AnnouncementRules.decide(check(now = at(9, 0)))

        assertTrue(decision is AnnouncementDecision.Show)
    }

    @Test
    fun `Given the last minute of the window When an announcement arrives Then it shows`() {
        val decision = AnnouncementRules.decide(check(now = at(20, 59)))

        assertTrue(decision is AnnouncementDecision.Show)
    }

    @Test
    fun `Given a minute before the window When an announcement arrives Then it skips as OutsideDeliveryWindow`() {
        val decision = AnnouncementRules.decide(check(now = at(8, 59)))

        assertEquals(skip(AnnouncementSkipReason.OutsideDeliveryWindow), decision)
    }

    @Test
    fun `Given the end of the window When an announcement arrives Then it skips as OutsideDeliveryWindow`() {
        val decision = AnnouncementRules.decide(check(now = at(21, 0)))

        assertEquals(skip(AnnouncementSkipReason.OutsideDeliveryWindow), decision)
    }

    @Test
    fun `Given the middle of the night When an announcement arrives Then it skips as OutsideDeliveryWindow`() {
        val decision = AnnouncementRules.decide(check(now = at(0)))

        assertEquals(skip(AnnouncementSkipReason.OutsideDeliveryWindow), decision)
    }

    @Test
    fun `Given a broadcast was shown today When an announcement arrives Then it skips as AlreadyShownToday`() {
        val lastDay = today

        val decision = AnnouncementRules.decide(check(lastBroadcastDay = lastDay))

        assertEquals(skip(AnnouncementSkipReason.AlreadyShownToday), decision)
    }

    @Test
    fun `Given the last broadcast day is after today When a broadcast arrives Then it skips as AlreadyShownToday`() {
        val lastDay = today.plusDays(1)

        val decision = AnnouncementRules.decide(check(lastBroadcastDay = lastDay))

        assertEquals(skip(AnnouncementSkipReason.AlreadyShownToday), decision)
    }

    @Test
    fun `Given a broadcast was shown yesterday When an announcement arrives Then it shows`() {
        val lastDay = today.minusDays(1)

        val decision = AnnouncementRules.decide(check(lastBroadcastDay = lastDay))

        assertTrue(decision is AnnouncementDecision.Show)
    }

    @Test
    fun `Given the 9 to 21 hours When checking the announcement window Then 9 00 to 20 59 is inside`() {
        assertFalse(AnnouncementRules.isWithinAnnouncementWindow(LocalTime.of(8, 59, 59)))
        assertTrue(AnnouncementRules.isWithinAnnouncementWindow(LocalTime.of(9, 0)))
        assertTrue(AnnouncementRules.isWithinAnnouncementWindow(LocalTime.of(14, 30)))
        assertTrue(AnnouncementRules.isWithinAnnouncementWindow(LocalTime.of(20, 59, 59, 999_999_999)))
        assertFalse(AnnouncementRules.isWithinAnnouncementWindow(LocalTime.of(21, 0)))
        assertFalse(AnnouncementRules.isWithinAnnouncementWindow(LocalTime.MIDNIGHT))
        assertFalse(AnnouncementRules.isWithinAnnouncementWindow(LocalTime.MAX))
    }

    @Test
    fun `Given an unreadable app version and a minimum When decided Then it skips as NotInAudience`() {
        val message = AnnouncementMessageFixture.mock.copy(audience = AnnouncementAudience(minVersionCode = 100L))

        assertEquals(
            skip(AnnouncementSkipReason.NotInAudience),
            AnnouncementRules.decide(check(message = message, appVersionCode = null)),
        )
    }

    @Test
    fun `Given an unreadable app version and a maximum When decided Then it skips as NotInAudience`() {
        val message = AnnouncementMessageFixture.mock.copy(audience = AnnouncementAudience(maxVersionCode = 100L))

        assertEquals(
            skip(AnnouncementSkipReason.NotInAudience),
            AnnouncementRules.decide(check(message = message, appVersionCode = null)),
        )
    }

    @Test
    fun `Given an unreadable app version and no version bounds When decided Then it shows`() {
        val decision = AnnouncementRules.decide(check(appVersionCode = null))

        assertTrue(decision is AnnouncementDecision.Show)
    }

    private val directOrigin = AnnouncementOrigin.Direct
    private val shownId = AnnouncementMessageFixture.mock.id

    @Test
    fun `Given a broadcast shown today When another broadcast arrives Then it skips as AlreadyShownToday`() {
        val decision = AnnouncementRules.decide(check(lastBroadcastDay = today))

        assertEquals(skip(AnnouncementSkipReason.AlreadyShownToday), decision)
    }

    @Test
    fun `Given a broadcast id already shown When it arrives again tomorrow Then it skips as AlreadyShownId`() {
        val decision = AnnouncementRules.decide(
            check(lastBroadcastDay = today.minusDays(1), shownIds = listOf(shownId)),
        )

        assertEquals(skip(AnnouncementSkipReason.AlreadyShownId), decision)
    }

    @Test
    fun `Given another id was shown before When a new broadcast arrives Then it shows`() {
        val decision = AnnouncementRules.decide(
            check(lastBroadcastDay = today.minusDays(1), shownIds = listOf(AnnouncementId("other"))),
        )

        assertTrue(decision is AnnouncementDecision.Show)
    }

    @Test
    fun `Given a broadcast shown today and an id already shown When decided Then AlreadyShownToday comes first`() {
        val decision = AnnouncementRules.decide(check(lastBroadcastDay = today, shownIds = listOf(shownId)))

        assertEquals(skip(AnnouncementSkipReason.AlreadyShownToday), decision)
    }

    @Test
    fun `Given a direct message at night after a broadcast today with a shown id Then it shows`() {
        val decision = AnnouncementRules.decide(
            check(
                origin = directOrigin,
                now = at(3, 0),
                lastBroadcastDay = today,
                shownIds = listOf(shownId),
            ),
        )

        assertTrue(decision is AnnouncementDecision.Show)
    }

    @Test
    fun `Given a direct message and the toggle off Then it skips as TurnedOff`() {
        val decision = AnnouncementRules.decide(check(origin = directOrigin, isUserEnabled = false))

        assertEquals(skip(AnnouncementSkipReason.TurnedOff), decision)
    }

    @Test
    fun `Given a direct message and the remote switch off Then it skips as DisabledRemotely`() {
        val decision = AnnouncementRules.decide(check(origin = directOrigin, isRemotelyEnabled = false))

        assertEquals(skip(AnnouncementSkipReason.DisabledRemotely), decision)
    }

    @Test
    fun `Given a direct message outside the audience Then it skips as NotInAudience`() {
        val decision = AnnouncementRules.decide(
            check(origin = directOrigin, message = spanishOnly, languageTags = listOf("en-GB")),
        )

        assertEquals(skip(AnnouncementSkipReason.NotInAudience), decision)
    }

    @Test
    fun `Given a direct message without text Then it skips as MissingText`() {
        val decision = AnnouncementRules.decide(check(origin = directOrigin, message = noText))

        assertEquals(skip(AnnouncementSkipReason.MissingText), decision)
    }
}
