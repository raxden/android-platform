package com.raxdenstudios.platform.billing.domain

import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumNotStoredFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumPurchaseResult
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.billing.testing.BillingFixture
import com.raxdenstudios.platform.billing.testing.ownedBefore
import com.raxdenstudios.platform.billing.testing.paid
import com.raxdenstudios.platform.billing.testing.pending
import com.raxdenstudios.platform.billing.testing.premiumEarly
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** What a purchase returns and when it stops being in progress, over the real sync, restore and repository. */
internal class PremiumPurchaseRulesTest {

    private val fixture = BillingFixture()
    private val syncPurchasesUseCase = SyncPurchasesUseCaseImpl(fixture.repository)
    private val useCase = PurchasePremiumUseCaseImpl(
        premiumRepository = fixture.repository,
        syncPurchasesUseCase = syncPurchasesUseCase,
        restorePurchasesUseCase = RestorePurchasesUseCaseImpl(syncPurchasesUseCase),
    )
    private val alreadyOwned: Answer<Unit, Failure> = Answer.Failure(BillingFailure.AlreadyOwned("owned"))
    private val offline = BillingFailure.Network("offline")

    private suspend fun buy() = useCase(PurchasePremiumUseCase.Params(premiumEarly))

    private suspend fun isInProgress() = fixture.repository.observePurchaseInProgress().first()

    private fun success(
        state: PremiumState,
        isRecovered: Boolean,
    ) = Answer.Success(PremiumPurchaseResult(state, isRecovered))

    @Test
    fun `Given a paid purchase When bought Then it is owned and not recovered`() = runTest {
        var asked: ProductId? = null
        fixture.store.onLaunchPurchase = { productId ->
            asked = productId
            Answer.Success(Unit)
        }
        fixture.store.lists(paid(premiumEarly))

        assertThat(buy()).isEqualTo(success(PremiumState.Owned, isRecovered = false))
        assertThat(asked).isEqualTo(premiumEarly)
    }

    @Test
    fun `Given a pending purchase When bought Then it is pending and not recovered`() = runTest {
        fixture.store.lists(pending())

        assertThat(buy()).isEqualTo(success(PremiumState.Pending, isRecovered = false))
    }

    @Test
    fun `Given the store says already owned When the restore finds it Then it is owned and recovered`() = runTest {
        fixture.store.onLaunchPurchase = { alreadyOwned }
        fixture.store.lists(paid())

        assertThat(buy()).isEqualTo(success(PremiumState.Owned, isRecovered = true))
    }

    @Test
    fun `Given the store says already owned When the restore finds other state Then it is not recovered`() = runTest {
        fixture.store.onLaunchPurchase = { alreadyOwned }

        fixture.store.lists()
        assertThat(buy()).isEqualTo(success(PremiumState.NotOwned, isRecovered = false))

        fixture.store.lists(pending())
        assertThat(buy()).isEqualTo(success(PremiumState.Pending, isRecovered = false))
    }

    @Test
    fun `Given the sync fails after the sheet When bought Then the failure says it was not stored`() = runTest {
        fixture.store.onQueryPurchases = { Answer.Failure(offline) }

        assertThat(buy())
            .isEqualTo(Answer.Failure(PremiumNotStoredFailure(PremiumNotStoredFailure.Step.Sync, offline)))
    }

    @Test
    fun `Given the restore fails after already owned When bought Then the failure says it was not stored`() = runTest {
        fixture.store.onLaunchPurchase = { alreadyOwned }
        fixture.store.onQueryPurchases = { Answer.Failure(offline) }

        assertThat(buy())
            .isEqualTo(Answer.Failure(PremiumNotStoredFailure(PremiumNotStoredFailure.Step.Restore, offline)))
    }

    @Test
    fun `Given the sheet fails When bought Then the failure is returned as it is and nothing is synced`() = runTest {
        val cancelled = Answer.Failure(BillingFailure.UserCancelled("closed"))
        fixture.givenStored(ownedBefore)
        fixture.store.onLaunchPurchase = { cancelled }
        fixture.store.onQueryPurchases = { error("must not be asked") }

        assertThat(buy()).isEqualTo(cancelled)
        assertThat(fixture.stored()).isEqualTo(ownedBefore)
    }

    @Test
    fun `Given a purchase When it runs Then it is in progress until its result is stored`() = runTest {
        fixture.store.onLaunchPurchase = {
            assertThat(isInProgress()).isEqualTo(Answer.Success(true))
            Answer.Success(Unit)
        }
        fixture.store.onQueryPurchases = {
            assertThat(isInProgress()).isEqualTo(Answer.Success(true))
            Answer.Success(listOf(paid()))
        }

        buy()

        assertThat(isInProgress()).isEqualTo(Answer.Success(false))
    }

    @Test
    fun `Given a purchase that fails When it ends Then it is not in progress`() = runTest {
        fixture.store.onLaunchPurchase = { Answer.Failure(offline) }

        buy()

        assertThat(isInProgress()).isEqualTo(Answer.Success(false))
    }

    @Test
    fun `Given a purchase with the sheet open When the caller is cancelled Then it is not in progress`() = runTest {
        fixture.store.onLaunchPurchase = { awaitCancellation() }
        val purchase = launch { buy() }
        testScheduler.runCurrent()
        assertThat(isInProgress()).isEqualTo(Answer.Success(true))

        purchase.cancelAndJoin()

        assertThat(isInProgress()).isEqualTo(Answer.Success(false))
    }

    @Test
    fun `Given a store that throws When bought Then it is not in progress`() = runTest {
        fixture.store.onLaunchPurchase = { error("broken store") }

        assertThat(runCatching { buy() }.isFailure).isTrue()

        assertThat(isInProgress()).isEqualTo(Answer.Success(false))
    }
}
