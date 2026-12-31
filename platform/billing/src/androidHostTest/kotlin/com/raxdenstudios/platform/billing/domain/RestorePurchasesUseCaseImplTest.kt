package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class RestorePurchasesUseCaseImplTest {

    private val syncPurchasesUseCase: SyncPurchasesUseCase = mockk()

    private val useCase = RestorePurchasesUseCaseImpl(syncPurchasesUseCase)

    @Test
    fun `Given the sync succeeds When restored Then its state is returned`() = runTest {
        coEvery { syncPurchasesUseCase(any()) } returns Answer.Success(PremiumState.Owned)

        assertEquals(Answer.Success(PremiumState.Owned), useCase(RestorePurchasesUseCase.Params))
    }

    @Test
    fun `Given the sync fails When restored Then its failure is returned`() = runTest {
        val failure = Answer.Failure(BillingFailure.Network("network"))
        coEvery { syncPurchasesUseCase(any()) } returns failure

        assertEquals(failure, useCase(RestorePurchasesUseCase.Params))
    }
}
