package com.raxdenstudios.platform.billing.domain

import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.MutexSuspendLock
import com.raxdenstudios.commons.coroutines.SuspendLock
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement.Status
import com.raxdenstudios.platform.billing.domain.model.PremiumPurchase
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.store.StorePurchase
import com.raxdenstudios.platform.billing.testing.premium
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

/** The acknowledgement and the lock; which purchase grants what is in [PremiumSyncRulesTest]. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SyncPurchasesUseCaseImplTest {

    private val premiumRepository: PremiumRepository = mockk()

    private val useCase = SyncPurchasesUseCaseImpl(premiumRepository, MutexSuspendLock())

    private val token = PurchaseToken("token")
    private val purchased = PremiumPurchase(
        productId = premium,
        token = token,
        state = PremiumPurchase.State.Purchased,
        isAcknowledged = false,
        purchasedAtMillis = PURCHASED_AT,
    )

    @Before
    fun setUp() {
        coEvery { premiumRepository.getEntitlement() } returns Answer.Success(PremiumEntitlement.default)
        coEvery { premiumRepository.acknowledgePurchase(any()) } returns Answer.Success(Unit)
        coEvery { premiumRepository.saveEntitlement(any(), any(), any()) } returns Answer.Success(Unit)
    }

    private fun listOfVerified(
        vararg purchases: PremiumPurchase,
    ): Answer<List<StorePurchase>, Failure> = Answer.Success(purchases.map { StorePurchase.Verified(it) })

    @Test
    fun `Given a purchased and not acknowledged purchase When synced Then it is acknowledged and granted`() = runTest {
        coEvery { premiumRepository.getPurchases() } returns listOfVerified(purchased)

        val answer = useCase(SyncPurchasesUseCase.Params)

        assertThat(answer).isEqualTo(Answer.Success(PremiumState.Owned))
        coVerify(exactly = 1) { premiumRepository.acknowledgePurchase(token) }
        coVerify(exactly = 1) { premiumRepository.saveEntitlement(Status.Owned, token, PURCHASED_AT) }
    }

    @Test
    fun `Given an acknowledged purchase When synced Then it is granted without acknowledging`() = runTest {
        coEvery { premiumRepository.getPurchases() } returns listOfVerified(purchased.copy(isAcknowledged = true))

        val answer = useCase(SyncPurchasesUseCase.Params)

        assertThat(answer).isEqualTo(Answer.Success(PremiumState.Owned))
        coVerify(exactly = 0) { premiumRepository.acknowledgePurchase(any()) }
        coVerify(exactly = 1) { premiumRepository.saveEntitlement(Status.Owned, token, PURCHASED_AT) }
    }

    @Test
    fun `Given a stale empty result When a newer sync sees Owned Then Owned is stored last`() = runTest {
        val firstQuery = CompletableDeferred<Answer<List<StorePurchase>, Failure>>()
        coEvery { premiumRepository.getPurchases() } coAnswers { firstQuery.await() } andThen
            listOfVerified(purchased.copy(isAcknowledged = true))
        val first = async { useCase(SyncPurchasesUseCase.Params) }
        val second = async { useCase(SyncPurchasesUseCase.Params) }
        runCurrent()

        firstQuery.complete(Answer.Success(emptyList()))
        first.await()
        second.await()

        coVerifyOrder {
            premiumRepository.saveEntitlement(Status.NotOwned, null, null)
            premiumRepository.saveEntitlement(Status.Owned, token, PURCHASED_AT)
        }
    }

    @Test
    fun `Given two syncs When the second query sees it acknowledged Then the acknowledge is sent once`() = runTest {
        coEvery { premiumRepository.getPurchases() } returns listOfVerified(purchased) andThen
            listOfVerified(purchased.copy(isAcknowledged = true))

        useCase(SyncPurchasesUseCase.Params)
        useCase(SyncPurchasesUseCase.Params)

        coVerify(exactly = 1) { premiumRepository.acknowledgePurchase(token) }
        coVerify(exactly = 2) { premiumRepository.saveEntitlement(Status.Owned, token, PURCHASED_AT) }
    }

    @Test
    fun `Given a lock When synced Then the whole sync runs inside it`() = runTest {
        val steps = mutableListOf<String>()
        val lock = object : SuspendLock {
            override suspend fun <T> withLock(
                block: suspend () -> T,
            ): T {
                steps += "lock"
                return block().also { steps += "unlock" }
            }
        }
        coEvery { premiumRepository.getPurchases() } coAnswers {
            steps += "query"
            listOfVerified(purchased)
        }
        coEvery { premiumRepository.getEntitlement() } coAnswers {
            steps += "read"
            Answer.Success(PremiumEntitlement.default)
        }
        coEvery { premiumRepository.acknowledgePurchase(any()) } coAnswers {
            steps += "acknowledge"
            Answer.Success(Unit)
        }
        coEvery { premiumRepository.saveEntitlement(any(), any(), any()) } coAnswers {
            steps += "store"
            Answer.Success(Unit)
        }

        SyncPurchasesUseCaseImpl(premiumRepository, lock)(SyncPurchasesUseCase.Params)

        assertThat(steps).containsExactly("lock", "query", "read", "acknowledge", "store", "unlock").inOrder()
    }

    private companion object {
        const val PURCHASED_AT = 1_790_000_000_000L
    }
}
