package com.raxdenstudios.platform.billing.domain

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

internal class ObservePurchaseUpdatesUseCaseImplTest {

    private val premiumRepository: PremiumRepository = mockk()

    private val useCase = ObservePurchaseUpdatesUseCaseImpl(premiumRepository)

    @Test
    fun `Given the repository reports updates When observed Then they are emitted as they come`() = runTest {
        val failure = Answer.Failure(BillingFailure.Network("network"))
        every { premiumRepository.observePurchaseUpdates() } returns flowOf(Answer.Success(Unit), failure)

        useCase(ObservePurchaseUpdatesUseCase.Params).test {
            assertThat(awaitItem()).isEqualTo(Answer.Success(Unit))
            assertThat(awaitItem()).isEqualTo(failure)
            awaitComplete()
        }
    }
}
