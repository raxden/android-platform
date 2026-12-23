package com.raxdenstudios.platform.announcement.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.announcement.data.repository.AnnouncementLogRepository
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementDecision
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementLog
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementMessageFixture
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementOrigin
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementSkipReason
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementText
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.notification.domain.AreNotificationsEnabledUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

internal class DecideAnnouncementUseCaseImplTest {

    private val areNotificationsEnabledUseCase: AreNotificationsEnabledUseCase = mockk()
    private val announcementsEnabledProvider: AnnouncementsEnabledProvider = mockk()
    private val userToggle: AnnouncementUserToggle = mockk()
    private val logRepository: AnnouncementLogRepository = mockk()
    private val extraRule: AnnouncementExtraRule = mockk()

    private val today = LocalDate.of(2027, 1, 15)
    private val midday = LocalDateTime.of(today, LocalTime.NOON)
    private val night = LocalDateTime.of(today, LocalTime.of(3, 0))
    private val message = AnnouncementMessageFixture.mock
    private val shown = AnnouncementDecision.Show(
        AnnouncementText("Hay un mundo nuevo", "Te esperan veinte niveles nuevos."),
    )

    private lateinit var useCase: DecideAnnouncementUseCaseImpl

    @Before
    fun setUp() {
        coEvery { areNotificationsEnabledUseCase(any()) } returns Answer.Success(true)
        coEvery { announcementsEnabledProvider.isEnabled() } returns true
        coEvery { userToggle.isEnabled() } returns true
        coEvery { logRepository.read() } returns Answer.Success(AnnouncementLog.Empty)
        coEvery { extraRule.check(any(), any()) } returns null
        useCase = createUseCase(extraRule)
    }

    private fun createUseCase(
        extraRule: AnnouncementExtraRule?,
    ) = DecideAnnouncementUseCaseImpl(
        areNotificationsEnabledUseCase = areNotificationsEnabledUseCase,
        announcementsEnabledProvider = announcementsEnabledProvider,
        userToggle = userToggle,
        logRepository = logRepository,
        extraRule = extraRule,
    )

    private fun params(
        origin: AnnouncementOrigin = AnnouncementOrigin.Broadcast,
        now: LocalDateTime = midday,
    ) = DecideAnnouncementUseCase.Params(
        message = message,
        origin = origin,
        languageTags = listOf("es-ES"),
        appVersionCode = 1L,
        now = now,
    )

    private fun skip(
        reason: AnnouncementSkipReason,
    ) = Answer.Success(AnnouncementDecision.Skip(reason))

    @Test
    fun `Given everything is allowed When decided Then it shows the text in the device language`() = runTest {
        assertEquals(Answer.Success(shown), useCase(params()))
    }

    @Test
    fun `Given notifications are not allowed When decided Then it skips as PermissionDenied and reads nothing`() =
        runTest {
            coEvery { areNotificationsEnabledUseCase(any()) } returns Answer.Success(false)

            assertEquals(skip(AnnouncementSkipReason.PermissionDenied), useCase(params()))

            coVerify(exactly = 0) { announcementsEnabledProvider.isEnabled() }
            coVerify(exactly = 0) { userToggle.isEnabled() }
            coVerify(exactly = 0) { logRepository.read() }
            coVerify(exactly = 0) { extraRule.check(any(), any()) }
        }

    @Test
    fun `Given the permission cannot be read When decided Then it counts as denied`() = runTest {
        coEvery { areNotificationsEnabledUseCase(any()) } returns Answer.Failure(Failure.Unknown("system"))

        assertEquals(skip(AnnouncementSkipReason.PermissionDenied), useCase(params()))
    }

    @Test
    fun `Given the permission is denied and the switches are off When decided Then PermissionDenied comes first`() =
        runTest {
            coEvery { areNotificationsEnabledUseCase(any()) } returns Answer.Success(false)
            coEvery { announcementsEnabledProvider.isEnabled() } returns false
            coEvery { userToggle.isEnabled() } returns false

            assertEquals(skip(AnnouncementSkipReason.PermissionDenied), useCase(params()))
        }

    @Test
    fun `Given the remote switch is off When decided Then it skips as DisabledRemotely`() = runTest {
        coEvery { announcementsEnabledProvider.isEnabled() } returns false

        assertEquals(skip(AnnouncementSkipReason.DisabledRemotely), useCase(params()))
    }

    @Test
    fun `Given the user toggle is off When decided Then it skips as TurnedOff`() = runTest {
        coEvery { userToggle.isEnabled() } returns false

        assertEquals(skip(AnnouncementSkipReason.TurnedOff), useCase(params()))
    }

    @Test
    fun `Given both switches are off When decided Then DisabledRemotely comes before TurnedOff`() = runTest {
        coEvery { announcementsEnabledProvider.isEnabled() } returns false
        coEvery { userToggle.isEnabled() } returns false

        assertEquals(skip(AnnouncementSkipReason.DisabledRemotely), useCase(params()))
    }

    @Test
    fun `Given the user toggle is off and a broadcast shown today When decided Then TurnedOff comes before the day`() =
        runTest {
            coEvery { userToggle.isEnabled() } returns false
            coEvery { logRepository.read() } returns Answer.Success(AnnouncementLog(today, emptyList()))

            assertEquals(skip(AnnouncementSkipReason.TurnedOff), useCase(params()))
        }

    @Test
    fun `Given the log cannot be read When decided Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("prefs"))
        coEvery { logRepository.read() } returns failure

        assertEquals(failure, useCase(params()))
        coVerify(exactly = 0) { extraRule.check(any(), any()) }
    }

    @Test
    fun `Given the log cannot be read and a switch is off When decided Then the failure is still returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("prefs"))
        coEvery { logRepository.read() } returns failure
        coEvery { userToggle.isEnabled() } returns false

        assertEquals(failure, useCase(params()))
    }

    @Test
    fun `Given a broadcast shown today When another broadcast arrives Then it skips as AlreadyShownToday`() = runTest {
        coEvery { logRepository.read() } returns Answer.Success(AnnouncementLog(today, emptyList()))

        assertEquals(skip(AnnouncementSkipReason.AlreadyShownToday), useCase(params()))
    }

    @Test
    fun `Given an id already shown When the broadcast arrives again Then it skips as AlreadyShownId`() = runTest {
        coEvery { logRepository.read() } returns
            Answer.Success(AnnouncementLog(today.minusDays(1), listOf(message.id)))

        assertEquals(skip(AnnouncementSkipReason.AlreadyShownId), useCase(params()))
    }

    @Test
    fun `Given a broadcast at night When decided Then it skips as OutsideDeliveryWindow`() = runTest {
        assertEquals(skip(AnnouncementSkipReason.OutsideDeliveryWindow), useCase(params(now = night)))
    }

    @Test
    fun `Given a direct message When decided Then the log is read but the window and the log rules are bypassed`() =
        runTest {
            coEvery { logRepository.read() } returns
                Answer.Success(AnnouncementLog(today, listOf(message.id)))

            val result = useCase(params(origin = AnnouncementOrigin.Direct, now = night))

            assertEquals(Answer.Success(shown), result)
            coVerify(exactly = 1) { logRepository.read() }
        }

    @Test
    fun `Given the extra rule defers When decided Then it skips with that reason`() = runTest {
        coEvery { extraRule.check(any(), any()) } returns AnnouncementSkipReason.DeferredToReminder

        assertEquals(skip(AnnouncementSkipReason.DeferredToReminder), useCase(params()))
    }

    @Test
    fun `Given the extra rule allows When decided Then it shows`() = runTest {
        assertEquals(Answer.Success(shown), useCase(params()))
        coVerify(exactly = 1) { extraRule.check(message, AnnouncementOrigin.Broadcast) }
    }

    @Test
    fun `Given a direct message When decided Then the extra rule gets the direct origin`() = runTest {
        useCase(params(origin = AnnouncementOrigin.Direct))

        coVerify(exactly = 1) { extraRule.check(message, AnnouncementOrigin.Direct) }
    }

    @Test
    fun `Given the rules skip When decided Then the extra rule is not asked`() = runTest {
        coEvery { userToggle.isEnabled() } returns false

        useCase(params())

        coVerify(exactly = 0) { extraRule.check(any(), any()) }
    }

    @Test
    fun `Given no extra rule is bound When decided Then it shows`() = runTest {
        useCase = createUseCase(extraRule = null)

        assertEquals(Answer.Success(shown), useCase(params()))
    }

    @Test
    fun `Given no extra rule is bound and the rules skip When decided Then the skip is returned`() = runTest {
        useCase = createUseCase(extraRule = null)
        coEvery { userToggle.isEnabled() } returns false

        assertEquals(skip(AnnouncementSkipReason.TurnedOff), useCase(params()))
    }

    @Test
    fun `Given another announcement id shown When a different one arrives Then it shows`() = runTest {
        coEvery { logRepository.read() } returns
            Answer.Success(AnnouncementLog(today.minusDays(1), listOf(AnnouncementId("other"))))

        assertEquals(Answer.Success(shown), useCase(params()))
    }
}
