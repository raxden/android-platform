package com.raxdenstudios.platform.billing.domain

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class ObservePremiumPurchaseInProgressUseCaseImplTest {

    private val premiumRepository: PremiumRepository = mockk()
    private val inProgress = MutableStateFlow<Answer<Boolean, Failure>>(Answer.Success(false))

    @Test
    fun `Given the repository state When observed Then it is passed through`() = runTest {
        every { premiumRepository.observePurchaseInProgress() } returns inProgress
        val useCase = ObservePremiumPurchaseInProgressUseCaseImpl(premiumRepository)

        useCase(ObservePremiumPurchaseInProgressUseCase.Params).test {
            assertEquals(Answer.Success(false), awaitItem())

            inProgress.value = Answer.Success(true)
            assertEquals(Answer.Success(true), awaitItem())

            val failure = Answer.Failure(Failure.Unknown("prefs"))
            inProgress.value = failure
            assertEquals(failure, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
