package com.raxdenstudios.platform.announcement.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.announcement.data.repository.AnnouncementTopicRepository
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class SyncAnnouncementTopicUseCaseImplTest {

    private val repository: AnnouncementTopicRepository = mockk()

    private lateinit var useCase: SyncAnnouncementTopicUseCaseImpl

    @Before
    fun setUp() {
        coEvery { repository.subscribe() } returns Answer.Success(Unit)
        coEvery { repository.unsubscribe() } returns Answer.Success(Unit)
        useCase = SyncAnnouncementTopicUseCaseImpl(repository)
    }

    @Test
    fun `Given announcements are on When synced Then the device subscribes and does not leave`() = runTest {
        val result = useCase(SyncAnnouncementTopicUseCase.Params(isEnabled = true))

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { repository.subscribe() }
        coVerify(exactly = 0) { repository.unsubscribe() }
    }

    @Test
    fun `Given announcements are off When synced Then the device leaves and does not subscribe`() = runTest {
        val result = useCase(SyncAnnouncementTopicUseCase.Params(isEnabled = false))

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { repository.unsubscribe() }
        coVerify(exactly = 0) { repository.subscribe() }
    }

    @Test
    fun `Given subscribing fails When synced on Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("fcm"))
        coEvery { repository.subscribe() } returns failure

        assertEquals(failure, useCase(SyncAnnouncementTopicUseCase.Params(isEnabled = true)))
    }

    @Test
    fun `Given leaving fails When synced off Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("fcm"))
        coEvery { repository.unsubscribe() } returns failure

        assertEquals(failure, useCase(SyncAnnouncementTopicUseCase.Params(isEnabled = false)))
    }
}
