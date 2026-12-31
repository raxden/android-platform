package com.raxdenstudios.platform.billing.domain

import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumOffer
import com.raxdenstudios.platform.billing.testing.premium
import com.raxdenstudios.platform.billing.testing.premiumEarly
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

internal class GetPremiumOffersUseCaseImplTest {

    private val premiumRepository: PremiumRepository = mockk()

    private val useCase = GetPremiumOffersUseCaseImpl(premiumRepository)

    @Test
    fun `Given the repository has both offers When requested Then they are returned`() = runTest {
        val offers = listOf(
            PremiumOffer(premium, "4,99 €", 4_990_000L, "EUR"),
            PremiumOffer(premiumEarly, "1,99 €", 1_990_000L, "EUR"),
        )
        coEvery { premiumRepository.getPremiumOffers() } returns Answer.Success(offers)

        assertThat(useCase(GetPremiumOffersUseCase.Params)).isEqualTo(Answer.Success(offers))
    }

    @Test
    fun `Given the repository fails When requested Then the failure is returned`() = runTest {
        val failure = Answer.Failure(BillingFailure.Unavailable("unavailable"))
        coEvery { premiumRepository.getPremiumOffers() } returns failure

        assertThat(useCase(GetPremiumOffersUseCase.Params)).isEqualTo(failure)
    }
}
