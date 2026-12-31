package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.billing.testing.premium
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

/** When the progress of a purchase ends; its results are in [PremiumPurchaseRulesTest]. */
internal class PurchasePremiumUseCaseImplTest {

    private val premiumRepository: PremiumRepository = mockk()
    private val syncPurchasesUseCase: SyncPurchasesUseCase = mockk()
    private val restorePurchasesUseCase: RestorePurchasesUseCase = mockk()

    private val useCase = PurchasePremiumUseCaseImpl(premiumRepository, syncPurchasesUseCase, restorePurchasesUseCase)

    @Before
    fun setUp() {
        coEvery { premiumRepository.startPurchase() } returns Answer.Success(Unit)
        coEvery { premiumRepository.finishPurchase() } returns Answer.Success(Unit)
    }

    @Test
    fun `Given the item is already owned When purchased Then it finishes after the restore`() = runTest {
        coEvery { premiumRepository.purchasePremium(premium) } returns
            Answer.Failure(BillingFailure.AlreadyOwned("owned"))
        coEvery { restorePurchasesUseCase(any()) } returns Answer.Success(PremiumState.Owned)

        useCase(PurchasePremiumUseCase.Params(premium))

        coVerifyOrder {
            premiumRepository.startPurchase()
            premiumRepository.purchasePremium(premium)
            restorePurchasesUseCase(any())
            premiumRepository.finishPurchase()
        }
    }

    @Test
    fun `Given the sync fails When purchased Then the purchase is finished`() = runTest {
        coEvery { premiumRepository.purchasePremium(premium) } returns Answer.Success(Unit)
        coEvery { syncPurchasesUseCase(any()) } returns Answer.Failure(BillingFailure.Network("network"))

        useCase(PurchasePremiumUseCase.Params(premium))

        coVerify(exactly = 1) { premiumRepository.finishPurchase() }
    }
}
