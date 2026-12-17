package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.ConsentOptions
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.test.testFailure
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class GetConsentOptionsUseCaseImplTest {

    private val repository: ConsentRepository = mockk()

    private val useCase = GetConsentOptionsUseCaseImpl(repository = repository)

    @Test
    fun `Given the default policy When invoked Then everything is on`() = runTest {
        coEvery { repository.getPolicy() } returns Answer.Success(ConsentPolicy())

        assertEquals(Answer.Success(ConsentOptions()), useCase(GetConsentOptionsUseCase.Params))
    }

    @Test
    fun `Given a policy with options When invoked Then they are the options of the policy`() = runTest {
        val options = ConsentOptions(canChooseSeparately = false, isAnalyticsOn = false, isCrashReportsOn = true)
        coEvery { repository.getPolicy() } returns Answer.Success(ConsentPolicy(options = options))

        assertEquals(Answer.Success(options), useCase(GetConsentOptionsUseCase.Params))
    }

    @Test
    fun `Given a mixed policy When invoked Then each option is kept`() = runTest {
        val options = ConsentOptions(canChooseSeparately = true, isAnalyticsOn = true, isCrashReportsOn = false)
        coEvery { repository.getPolicy() } returns Answer.Success(ConsentPolicy(options = options))

        assertEquals(Answer.Success(options), useCase(GetConsentOptionsUseCase.Params))
    }

    @Test
    fun `Given the policy cannot be read When invoked Then the failure is returned`() = runTest {
        coEvery { repository.getPolicy() } returns Answer.Failure(testFailure)

        assertEquals(Answer.Failure(testFailure), useCase(GetConsentOptionsUseCase.Params))
    }
}
