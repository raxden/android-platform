package com.raxdenstudios.platform.whatsnew.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.whatsnew.data.repository.WhatsNewRepository
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion
import com.raxdenstudios.platform.whatsnew.test.testFailure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

internal class SaveWhatsNewSeenUseCaseImplTest {

    private val repository: WhatsNewRepository = mockk()

    private val useCase = SaveWhatsNewSeenUseCaseImpl(repository = repository)

    @Before
    fun setUp() {
        coEvery { repository.saveLastSeen(any()) } returns Answer.Success(Unit)
    }

    @Test
    fun `Given a valid version When invoked Then saves it as seen`() = runTest {
        val result = useCase(SaveWhatsNewSeenUseCase.Params("1.16.0"))

        assertEquals(Answer.Success(Unit), result)
        coVerify { repository.saveLastSeen(AppVersion(1, 16, 0)) }
    }

    @Test
    fun `Given a version with a suffix When invoked Then saves it without the suffix`() = runTest {
        useCase(SaveWhatsNewSeenUseCase.Params("1.16.0-debug"))

        coVerify { repository.saveLastSeen(AppVersion(1, 16, 0)) }
    }

    @Test
    fun `Given a version that cannot be parsed When invoked Then returns Failure and saves nothing`() = runTest {
        val result = useCase(SaveWhatsNewSeenUseCase.Params("garbage"))

        assertTrue(result is Answer.Failure && result.value is Failure.Unknown)
        coVerify(exactly = 0) { repository.saveLastSeen(any()) }
    }

    @Test
    fun `Given the repository fails When invoked Then returns that Failure`() = runTest {
        coEvery { repository.saveLastSeen(any()) } returns Answer.Failure(testFailure)

        val result = useCase(SaveWhatsNewSeenUseCase.Params("1.16.0"))

        assertEquals(Answer.Failure(testFailure), result)
    }
}
