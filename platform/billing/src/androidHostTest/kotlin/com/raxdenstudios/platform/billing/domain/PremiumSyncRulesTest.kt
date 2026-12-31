package com.raxdenstudios.platform.billing.domain

import app.cash.turbine.Event
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.BillingIssue
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PremiumNotStoredFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.billing.domain.model.PurchaseNotJudgedReason
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.store.StorePurchase
import com.raxdenstudios.platform.billing.testing.BillingFixture
import com.raxdenstudios.platform.billing.testing.NOW_MILLIS
import com.raxdenstudios.platform.billing.testing.notJudged
import com.raxdenstudios.platform.billing.testing.ownedBefore
import com.raxdenstudios.platform.billing.testing.paid
import com.raxdenstudios.platform.billing.testing.pending
import com.raxdenstudios.platform.billing.testing.premium
import com.raxdenstudios.platform.billing.testing.premiumEarly
import com.raxdenstudios.platform.billing.testing.rejected
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** When Premium is granted, kept or taken away, over the real repository and the real stored entitlement. */
internal class PremiumSyncRulesTest {

    private val fixture = BillingFixture()

    private fun useCase() = SyncPurchasesUseCaseImpl(fixture.repository)

    private suspend fun sync() = useCase()(SyncPurchasesUseCase.Params)

    private fun paidAt(
        productId: ProductId,
        token: String,
        millis: Long?,
    ): StorePurchase = StorePurchase.Verified(
        (paid(productId, token) as StorePurchase.Verified).purchase.copy(purchasedAtMillis = millis),
    )

    @Test
    fun `Given Premium stored When the store lists nothing Then Premium is taken away`() = runTest {
        fixture.givenStored(ownedBefore)
        fixture.store.lists()

        assertThat(sync()).isEqualTo(Answer.Success(PremiumState.NotOwned))
        assertThat(fixture.stored())
            .isEqualTo(PremiumEntitlement(PremiumEntitlement.Status.NotOwned, token = null, NOW_MILLIS))
    }

    @Test
    fun `Given Premium stored When every purchase is rejected Then Premium is taken away and it is reported`() =
        runTest {
            fixture.givenStored(ownedBefore)
            fixture.store.lists(rejected(premium), rejected(premiumEarly))

            fixture.repository.observeBillingIssues().test {
                assertThat(sync()).isEqualTo(Answer.Success(PremiumState.NotOwned))
                assertThat(awaitItem()).isEqualTo(Answer.Success(BillingIssue.PurchaseRejected(premium)))
                assertThat(awaitItem()).isEqualTo(Answer.Success(BillingIssue.PurchaseRejected(premiumEarly)))
            }
            assertThat(fixture.stored().status).isEqualTo(PremiumEntitlement.Status.NotOwned)
        }

    @Test
    fun `Given Premium stored When the store cannot be asked Then the failure is returned and it is kept`() = runTest {
        val offline = Answer.Failure(BillingFailure.Network("offline"))
        fixture.givenStored(ownedBefore)
        fixture.store.onQueryPurchases = { offline }

        assertThat(sync()).isEqualTo(offline)
        assertThat(fixture.stored()).isEqualTo(ownedBefore)
    }

    @Test
    fun `Given Premium stored When a purchase is not judged Then it is kept as it was for every reason`() = runTest {
        fixture.givenStored(ownedBefore)

        PurchaseNotJudgedReason.entries.forEach { reason ->
            fixture.store.lists(notJudged(reason))
            fixture.repository.observeBillingIssues().test {
                assertThat(sync()).isInstanceOf(Answer.Failure::class.java)
                assertThat(awaitItem()).isEqualTo(Answer.Success(BillingIssue.PurchaseNotJudged(premium, reason)))
                expectNoEvents()
            }
            assertThat(fixture.stored()).isEqualTo(ownedBefore)
        }
    }

    @Test
    fun `Given nothing stored When a purchase is not judged Then Premium is never granted`() = runTest {
        PurchaseNotJudgedReason.entries.forEach { reason ->
            fixture.store.lists(notJudged(reason))

            assertThat(sync()).isInstanceOf(Answer.Failure::class.java)
            assertThat(fixture.stored()).isEqualTo(PremiumEntitlement.default)
        }
    }

    @Test
    fun `Given a purchase not judged When synced Then the failure tells the key from the state`() = runTest {
        fun Answer<PremiumState, *>.failure() = (this as Answer.Failure).value

        fixture.store.lists(notJudged(PurchaseNotJudgedReason.MissingLicenseKey))
        assertThat(sync().failure()).isInstanceOf(BillingFailure.SignatureCheckUnavailable::class.java)

        fixture.store.lists(notJudged(PurchaseNotJudgedReason.InvalidLicenseKey))
        assertThat(sync().failure()).isInstanceOf(BillingFailure.SignatureCheckUnavailable::class.java)

        fixture.store.lists(notJudged(PurchaseNotJudgedReason.UnknownState))
        assertThat(sync().failure()).isInstanceOf(BillingFailure.UnknownPurchaseState::class.java)
    }

    @Test
    fun `Given Premium stored When one purchase is rejected and other not judged Then it is kept`() = runTest {
        fixture.givenStored(ownedBefore)
        fixture.store.lists(rejected(premium), notJudged(PurchaseNotJudgedReason.UnknownState, premiumEarly))

        assertThat(sync()).isInstanceOf(Answer.Failure::class.java)
        assertThat(fixture.stored()).isEqualTo(ownedBefore)
    }

    @Test
    fun `Given a paid purchase after every other kind When synced Then the paid one wins`() = runTest {
        fixture.store.lists(
            rejected(premiumEarly),
            notJudged(PurchaseNotJudgedReason.UnknownState, premiumEarly),
            pending(premiumEarly),
            paid(premium, token = "paid"),
        )

        assertThat(sync()).isEqualTo(Answer.Success(PremiumState.Owned))
        assertThat(fixture.stored()).isEqualTo(
            PremiumEntitlement(
                status = PremiumEntitlement.Status.Owned,
                token = PurchaseToken("paid"),
                updatedAtMillis = NOW_MILLIS,
                purchasedAtMillis = 700L,
            ),
        )
    }

    @Test
    fun `Given Premium stored When one purchase is pending and other not judged Then it is kept and reported`() =
        runTest {
            fixture.givenStored(ownedBefore)

            PurchaseNotJudgedReason.entries.forEach { reason ->
                fixture.store.lists(pending(premium), notJudged(reason, premiumEarly))
                fixture.repository.observeBillingIssues().test {
                    assertThat(sync()).isInstanceOf(Answer.Failure::class.java)
                    assertThat(awaitItem())
                        .isEqualTo(Answer.Success(BillingIssue.PurchaseNotJudged(premiumEarly, reason)))
                    expectNoEvents()
                }
                assertThat(fixture.stored()).isEqualTo(ownedBefore)
            }
        }

    @Test
    fun `Given Premium not owned When one purchase is not judged and other pending Then the pending one is stored`() =
        runTest {
            val notOwned = listOf(PremiumEntitlement.Status.NotOwned, PremiumEntitlement.Status.Pending)
            fixture.store.lists(
                notJudged(PurchaseNotJudgedReason.UnknownState, premiumEarly),
                pending(premium, token = "pending"),
            )

            notOwned.forEach { status ->
                fixture.givenStored(PremiumEntitlement(status, token = null, updatedAtMillis = 1_000L))

                assertThat(sync()).isEqualTo(Answer.Success(PremiumState.Pending))
                assertThat(fixture.stored().status).isEqualTo(PremiumEntitlement.Status.Pending)
                assertThat(fixture.stored().token).isEqualTo(PurchaseToken("pending"))
            }
            assertThat(fixture.store.acknowledged).isEmpty()
        }

    @Test
    fun `Given Premium stored When the only purchase is pending Then the pending one is stored`() = runTest {
        fixture.givenStored(ownedBefore)
        fixture.store.lists(pending(premium, token = "pending"))

        assertThat(sync()).isEqualTo(Answer.Success(PremiumState.Pending))
        assertThat(fixture.stored().token).isEqualTo(PurchaseToken("pending"))
    }

    @Test
    fun `Given Premium granted while a sync waits When it runs Then it sees the new state and keeps it`() = runTest {
        fixture.store.onQueryPurchases = {
            delay(100)
            Answer.Success(listOf(paid(token = "paid")))
        }
        val first = async { sync() }
        testScheduler.runCurrent()
        val second = async { sync() }
        testScheduler.runCurrent()
        fixture.store.onQueryPurchases = {
            Answer.Success(listOf(pending(premium), notJudged(PurchaseNotJudgedReason.UnknownState, premiumEarly)))
        }

        assertThat(first.await()).isEqualTo(Answer.Success(PremiumState.Owned))
        assertThat(second.await()).isInstanceOf(Answer.Failure::class.java)
        assertThat(fixture.stored().token).isEqualTo(PurchaseToken("paid"))
    }

    @Test
    fun `Given Premium stored When its own purchase is rejected Then it is kept and reported`() = runTest {
        val before = rejected(premium, token = "before")
        fixture.givenStored(ownedBefore)

        listOf(
            listOf(before),
            listOf(rejected(premiumEarly), before),
            listOf(pending(premiumEarly), before),
        ).forEach { purchases ->
            fixture.store.lists(*purchases.toTypedArray())
            fixture.repository.observeBillingIssues().test {
                val failure = (sync() as Answer.Failure).value
                assertThat(failure).isInstanceOf(BillingFailure.SignatureCheckUnavailable::class.java)
                val issues = cancelAndConsumeRemainingEvents().map { event -> (event as Event.Item).value }
                assertThat(issues).contains(Answer.Success(BillingIssue.PurchaseRejected(premium)))
            }
            assertThat(fixture.stored()).isEqualTo(ownedBefore)
        }
    }

    @Test
    fun `Given Premium stored When its purchase is rejected and other is paid Then the paid one is stored`() = runTest {
        fixture.givenStored(ownedBefore)
        fixture.store.lists(rejected(premium, token = "before"), paid(premiumEarly, token = "paid"))

        assertThat(sync()).isEqualTo(Answer.Success(PremiumState.Owned))
        assertThat(fixture.stored().token).isEqualTo(PurchaseToken("paid"))
    }

    @Test
    fun `Given Premium not owned When the stored purchase is rejected Then nothing is granted or kept`() = runTest {
        fixture.givenStored(ownedBefore.copy(status = PremiumEntitlement.Status.Pending))
        fixture.store.lists(rejected(premium, token = "before"))

        assertThat(sync()).isEqualTo(Answer.Success(PremiumState.NotOwned))
        assertThat(fixture.stored().status).isEqualTo(PremiumEntitlement.Status.NotOwned)
    }

    @Test
    fun `Given Premium stored and its purchase rejected When other is bought Then it is not a success`() = runTest {
        val sync = useCase()
        val purchase = PurchasePremiumUseCaseImpl(fixture.repository, sync, RestorePurchasesUseCaseImpl(sync))
        val params = PurchasePremiumUseCase.Params(premiumEarly)
        fixture.givenStored(ownedBefore)
        fixture.store.lists(rejected(premium, token = "before"), rejected(premiumEarly, token = "new"))

        val bought = (purchase(params) as Answer.Failure).value as PremiumNotStoredFailure
        assertThat(bought.step).isEqualTo(PremiumNotStoredFailure.Step.Sync)

        fixture.store.onLaunchPurchase = { Answer.Failure(BillingFailure.AlreadyOwned("owned")) }
        val restored = (purchase(params) as Answer.Failure).value as PremiumNotStoredFailure
        assertThat(restored.step).isEqualTo(PremiumNotStoredFailure.Step.Restore)
        assertThat(fixture.stored()).isEqualTo(ownedBefore)
    }

    @Test
    fun `Given several paid purchases When synced Then the first is stored with the earliest known time`() = runTest {
        fixture.store.lists(
            paidAt(premium, token = "first", millis = null),
            paidAt(premiumEarly, token = "second", millis = 600L),
            paidAt(premiumEarly, token = "third", millis = 300L),
        )

        assertThat(sync()).isEqualTo(Answer.Success(PremiumState.Owned))
        assertThat(fixture.stored().token).isEqualTo(PurchaseToken("first"))
        assertThat(fixture.stored().purchasedAtMillis).isEqualTo(300L)
    }

    @Test
    fun `Given Premium stored When its purchase is still paid Then its token is kept and the first acknowledged`() =
        runTest {
            fixture.givenStored(ownedBefore)
            fixture.store.lists(
                paid(premiumEarly, token = "new", isAcknowledged = false),
                paid(premium, token = "before"),
            )

            assertThat(sync()).isEqualTo(Answer.Success(PremiumState.Owned))
            assertThat(fixture.stored().token).isEqualTo(PurchaseToken("before"))
            assertThat(fixture.store.acknowledged).containsExactly(PurchaseToken("new"))
        }

    @Test
    fun `Given Premium stored When its purchase is not listed and other is paid Then the token changes`() = runTest {
        fixture.givenStored(ownedBefore)
        fixture.store.lists(paid(premiumEarly, token = "new"))

        assertThat(sync()).isEqualTo(Answer.Success(PremiumState.Owned))
        assertThat(fixture.stored().token).isEqualTo(PurchaseToken("new"))
    }

    @Test
    fun `Given a paid purchase not acknowledged When that fails Then Premium is granted and it is reported`() =
        runTest {
            val offline = BillingFailure.Network("offline")
            fixture.store.lists(paid(token = "paid", isAcknowledged = false))
            fixture.store.acknowledgeAnswer = Answer.Failure(offline)

            fixture.repository.observeBillingIssues().test {
                assertThat(sync()).isEqualTo(Answer.Success(PremiumState.Owned))
                assertThat(awaitItem()).isEqualTo(Answer.Success(BillingIssue.AcknowledgeFailed(offline)))
            }
            assertThat(fixture.store.acknowledged).containsExactly(PurchaseToken("paid"))
        }

    @Test
    fun `Given a write that fails When synced Then the failure is returned and the stored Premium is kept`() = runTest {
        fixture.givenStored(ownedBefore)
        fixture.store.lists()
        fixture.keyValueStore.failNextEdit()

        assertThat(sync()).isInstanceOf(Answer.Failure::class.java)
        assertThat(fixture.stored()).isEqualTo(ownedBefore)
    }

    @Test
    fun `Given several instances When they sync at once Then the queries never overlap`() = runTest {
        var running = 0
        var maxRunning = 0
        fixture.store.onQueryPurchases = {
            running++
            maxRunning = maxOf(maxRunning, running)
            delay(100)
            running--
            Answer.Success(emptyList())
        }

        List(3) { async { useCase()(SyncPurchasesUseCase.Params) } }.awaitAll()

        assertThat(maxRunning).isEqualTo(1)
    }

    @Test
    fun `Given a sync cancelled in the middle When another starts Then the lock is free`() = runTest {
        fixture.store.onQueryPurchases = { awaitCancellation() }
        val first = async { sync() }
        testScheduler.runCurrent()
        first.cancel()
        fixture.store.lists(paid())

        assertThat(sync()).isEqualTo(Answer.Success(PremiumState.Owned))
    }
}
