package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.test.testFailure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class RegisterConsentLaunchUseCaseImplTest {

    private val repository: ConsentRepository = mockk()

    private val useCase = RegisterConsentLaunchUseCaseImpl(repository = repository)

    @Test
    fun `Given a launch When invoked Then the repository registers it`() = runTest {
        coEvery { repository.registerLaunch() } returns Answer.Success(Unit)

        val result = useCase(RegisterConsentLaunchUseCase.Params)

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { repository.registerLaunch() }
    }

    @Test
    fun `Given the repository fails When invoked Then the failure is returned`() = runTest {
        coEvery { repository.registerLaunch() } returns Answer.Failure(testFailure)

        assertEquals(Answer.Failure(testFailure), useCase(RegisterConsentLaunchUseCase.Params))
    }
}
