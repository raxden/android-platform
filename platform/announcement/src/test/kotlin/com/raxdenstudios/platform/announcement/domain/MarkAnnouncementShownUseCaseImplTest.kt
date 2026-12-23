package com.raxdenstudios.platform.announcement.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.announcement.data.repository.AnnouncementLogRepository
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementOrigin
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

internal class MarkAnnouncementShownUseCaseImplTest {

    private val logRepository: AnnouncementLogRepository = mockk()

    private val useCase = MarkAnnouncementShownUseCaseImpl(logRepository)

    private val id = AnnouncementId("new_world_2027_01")
    private val day = LocalDate.of(2027, 1, 15)

    @Test
    fun `Given a broadcast When marked Then the repository saves it with the day and the origin`() = runTest {
        coEvery { logRepository.saveShown(any(), any(), any()) } returns Answer.Success(Unit)

        val result = useCase(MarkAnnouncementShownUseCase.Params(id, day, AnnouncementOrigin.Broadcast))

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { logRepository.saveShown(id, day, AnnouncementOrigin.Broadcast) }
    }

    @Test
    fun `Given a direct message When marked Then the origin is forwarded`() = runTest {
        coEvery { logRepository.saveShown(any(), any(), any()) } returns Answer.Success(Unit)

        useCase(MarkAnnouncementShownUseCase.Params(id, day, AnnouncementOrigin.Direct))

        coVerify(exactly = 1) { logRepository.saveShown(id, day, AnnouncementOrigin.Direct) }
    }

    @Test
    fun `Given the repository fails When marked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("prefs"))
        coEvery { logRepository.saveShown(any(), any(), any()) } returns failure

        assertEquals(failure, useCase(MarkAnnouncementShownUseCase.Params(id, day, AnnouncementOrigin.Broadcast)))
    }
}
