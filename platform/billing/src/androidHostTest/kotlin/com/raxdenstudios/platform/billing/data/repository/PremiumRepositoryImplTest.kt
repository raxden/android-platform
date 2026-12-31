package com.raxdenstudios.platform.billing.data.repository

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.datasource.local.BillingIssueLocalDataSource
import com.raxdenstudios.platform.billing.data.datasource.local.EntitlementLocalDataSource
import com.raxdenstudios.platform.billing.data.datasource.local.PurchaseProgressLocalDataSource
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.BillingIssue
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PremiumOffer
import com.raxdenstudios.platform.billing.domain.model.PurchaseNotJudgedReason
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.store.PremiumStoreGateway
import com.raxdenstudios.platform.billing.testing.notJudged
import com.raxdenstudios.platform.billing.testing.paid
import com.raxdenstudios.platform.billing.testing.pending
import com.raxdenstudios.platform.billing.testing.premium
import com.raxdenstudios.platform.billing.testing.premiumEarly
import com.raxdenstudios.platform.billing.testing.rejected
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Instant

internal class PremiumRepositoryImplTest {

    private val entitlementLocalDataSource: EntitlementLocalDataSource = mockk()
    private val purchaseProgressLocalDataSource: PurchaseProgressLocalDataSource = mockk()
    private val billingIssueLocalDataSource: BillingIssueLocalDataSource = mockk()
    private val storeGateway: PremiumStoreGateway = mockk()
    private val clock: Clock = mockk()

    private val repository = PremiumRepositoryImpl(
        entitlementLocalDataSource = entitlementLocalDataSource,
        purchaseProgressLocalDataSource = purchaseProgressLocalDataSource,
        billingIssueLocalDataSource = billingIssueLocalDataSource,
        storeGateway = storeGateway,
        clock = clock,
    )

    private val token = PurchaseToken("t")

    @Before
    fun setUp() {
        coEvery { billingIssueLocalDataSource.reportIssue(any()) } returns Answer.Success(Unit)
    }

    @Test
    fun `When the entitlement is observed Then it comes from the local data source`() = runTest {
        every { entitlementLocalDataSource.observeEntitlement() } returns
            flowOf(Answer.Success(PremiumEntitlement.default))

        repository.observeEntitlement().test {
            assertThat(awaitItem()).isEqualTo(Answer.Success(PremiumEntitlement.default))
            awaitComplete()
        }
    }

    @Test
    fun `When the entitlement is requested Then it comes from the local data source`() = runTest {
        coEvery { entitlementLocalDataSource.getEntitlement() } returns Answer.Success(PremiumEntitlement.default)

        assertThat(repository.getEntitlement()).isEqualTo(Answer.Success(PremiumEntitlement.default))
    }

    @Test
    fun `When the availability is observed Then it comes from the store`() = runTest {
        every { storeGateway.observeAvailability() } returns flowOf(Answer.Success(false))

        repository.observeBillingAvailability().test {
            assertThat(awaitItem()).isEqualTo(Answer.Success(false))
            awaitComplete()
        }
    }

    @Test
    fun `When the purchase updates are observed Then they come from the store`() = runTest {
        every { storeGateway.observePurchaseUpdates() } returns flowOf(Answer.Success(Unit))

        repository.observePurchaseUpdates().test {
            assertThat(awaitItem()).isEqualTo(Answer.Success(Unit))
            awaitComplete()
        }
    }

    @Test
    fun `When the billing issues are observed Then they come from the issue data source`() = runTest {
        val issue = BillingIssue.PurchaseRejected(premium)
        every { billingIssueLocalDataSource.observeIssues() } returns flowOf(Answer.Success(issue))

        repository.observeBillingIssues().test {
            assertThat(awaitItem()).isEqualTo(Answer.Success(issue))
            awaitComplete()
        }
    }

    @Test
    fun `When the offers are requested Then they come from the store`() = runTest {
        val offers = listOf(PremiumOffer(premium, "4,99 €", 4_990_000L, "EUR"))
        coEvery { storeGateway.queryOffers() } returns Answer.Success(offers)

        assertThat(repository.getPremiumOffers()).isEqualTo(Answer.Success(offers))
    }

    @Test
    fun `When a purchase is launched Then the store does it with the product`() = runTest {
        coEvery { storeGateway.launchPurchase(premiumEarly) } returns Answer.Success(Unit)

        assertThat(repository.purchasePremium(premiumEarly)).isEqualTo(Answer.Success(Unit))
        coVerify(exactly = 1) { storeGateway.launchPurchase(premiumEarly) }
    }

    @Test
    fun `Given verified purchases When requested Then they come from the store and nothing is reported`() = runTest {
        val purchases = listOf(paid(), pending())
        coEvery { storeGateway.queryPurchases() } returns Answer.Success(purchases)

        assertThat(repository.getPurchases()).isEqualTo(Answer.Success(purchases))
        coVerify(exactly = 0) { billingIssueLocalDataSource.reportIssue(any()) }
    }

    @Test
    fun `Given purchases rejected or not judged When requested Then each one is reported once`() = runTest {
        val purchases = listOf(
            rejected(premium),
            paid(),
            notJudged(PurchaseNotJudgedReason.UnknownState, premiumEarly),
            rejected(premiumEarly),
        )
        coEvery { storeGateway.queryPurchases() } returns Answer.Success(purchases)

        assertThat(repository.getPurchases()).isEqualTo(Answer.Success(purchases))
        coVerify(exactly = 1) {
            billingIssueLocalDataSource.reportIssue(BillingIssue.PurchaseRejected(premium))
        }
        coVerify(exactly = 1) {
            billingIssueLocalDataSource.reportIssue(
                BillingIssue.PurchaseNotJudged(premiumEarly, PurchaseNotJudgedReason.UnknownState),
            )
        }
        coVerify(exactly = 1) {
            billingIssueLocalDataSource.reportIssue(BillingIssue.PurchaseRejected(premiumEarly))
        }
        coVerify(exactly = 3) { billingIssueLocalDataSource.reportIssue(any()) }
    }

    @Test
    fun `Given the store cannot be asked When requested Then its failure is returned and nothing reported`() = runTest {
        val failure = Answer.Failure(BillingFailure.Network("offline"))
        coEvery { storeGateway.queryPurchases() } returns failure

        assertThat(repository.getPurchases()).isEqualTo(failure)
        coVerify(exactly = 0) { billingIssueLocalDataSource.reportIssue(any()) }
    }

    @Test
    fun `Given the store acknowledges When acknowledged Then it succeeds and nothing is reported`() = runTest {
        coEvery { storeGateway.acknowledgePurchase(token) } returns Answer.Success(Unit)

        assertThat(repository.acknowledgePurchase(token)).isEqualTo(Answer.Success(Unit))
        coVerify(exactly = 1) { storeGateway.acknowledgePurchase(token) }
        coVerify(exactly = 0) { billingIssueLocalDataSource.reportIssue(any()) }
    }

    @Test
    fun `Given the acknowledgement fails When acknowledged Then AcknowledgeFailed is reported once`() = runTest {
        val failure = BillingFailure.Network("offline")
        coEvery { storeGateway.acknowledgePurchase(token) } returns Answer.Failure(failure)

        assertThat(repository.acknowledgePurchase(token)).isEqualTo(Answer.Failure(failure))
        coVerify(exactly = 1) { billingIssueLocalDataSource.reportIssue(BillingIssue.AcknowledgeFailed(failure)) }
        coVerify(exactly = 1) { billingIssueLocalDataSource.reportIssue(any()) }
    }

    @Test
    fun `When the entitlement is saved Then it is stamped with the clock time`() = runTest {
        every { clock.now() } returns Instant.fromEpochMilliseconds(1_234L)
        val saved = slot<PremiumEntitlement>()
        coEvery { entitlementLocalDataSource.saveEntitlement(capture(saved)) } returns Answer.Success(Unit)

        val answer = repository.saveEntitlement(PremiumEntitlement.Status.Owned, token, 567L)

        assertThat(answer).isEqualTo(Answer.Success(Unit))
        assertThat(saved.captured).isEqualTo(
            PremiumEntitlement(
                status = PremiumEntitlement.Status.Owned,
                token = token,
                updatedAtMillis = 1_234L,
                purchasedAtMillis = 567L,
            ),
        )
        coVerify(exactly = 1) { entitlementLocalDataSource.saveEntitlement(any()) }
    }

    @Test
    fun `When the purchase progress is observed Then it comes from the progress data source`() = runTest {
        every { purchaseProgressLocalDataSource.observePurchaseInProgress() } returns flowOf(Answer.Success(true))

        repository.observePurchaseInProgress().test {
            assertThat(awaitItem()).isEqualTo(Answer.Success(true))
            awaitComplete()
        }
    }

    @Test
    fun `When a purchase starts Then the progress data source starts it`() = runTest {
        coEvery { purchaseProgressLocalDataSource.startPurchase() } returns Answer.Success(Unit)

        assertThat(repository.startPurchase()).isEqualTo(Answer.Success(Unit))
        coVerify(exactly = 1) { purchaseProgressLocalDataSource.startPurchase() }
    }

    @Test
    fun `When a purchase finishes Then the progress data source finishes it`() = runTest {
        coEvery { purchaseProgressLocalDataSource.finishPurchase() } returns Answer.Success(Unit)

        assertThat(repository.finishPurchase()).isEqualTo(Answer.Success(Unit))
        coVerify(exactly = 1) { purchaseProgressLocalDataSource.finishPurchase() }
    }
}
