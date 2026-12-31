package com.raxdenstudios.platform.billing.data.datasource.remote

import android.content.Context
import androidx.activity.ComponentActivity
import app.cash.turbine.test
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.ProductDetailsResult
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesResult
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.billing.activity.BillingActivityProvider
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.BillingFailureMapper
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.PremiumOfferDataMapper
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.StorePurchaseDataMapper
import com.raxdenstudios.platform.billing.data.security.PurchaseSignatureVerifier
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumOffer
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.testing.paid
import com.raxdenstudios.platform.billing.testing.premium
import com.raxdenstudios.platform.billing.testing.premiumEarly
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

/** The calls to Google Play; what a purchase needs from the licence key is in [PlayStoreGatewayKeyTest]. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class PlayStoreGatewayTest {

    private val context: Context = mockk { every { applicationContext } returns this }
    private val activityProvider: BillingActivityProvider = mockk()
    private val paramsFactory: BillingParamsFactory = mockk(relaxed = true)
    private val signatureVerifier: PurchaseSignatureVerifier = mockk { every { unavailableReason } returns null }
    private val purchaseDataMapper: StorePurchaseDataMapper = mockk()
    private val offerDataMapper: PremiumOfferDataMapper = mockk()
    private val failureMapper: BillingFailureMapper = mockk()
    private val billingClient: BillingClient = mockk(relaxed = true)
    private val stateListener = slot<BillingClientStateListener>()

    private val storePurchases = listOf(paid())
    private val unavailable = BillingFailure.Unavailable("unavailable")
    private val okResult = result(BillingResponseCode.OK)

    private lateinit var gateway: PlayStoreGateway

    private fun result(
        code: Int,
    ): BillingResult = BillingResult.newBuilder().setResponseCode(code).setDebugMessage("debug").build()

    private fun productDetails(
        id: String,
    ): ProductDetails = mockk { every { productId } returns id }

    private fun givenProducts(
        vararg productDetails: ProductDetails,
    ) {
        coEvery { billingClient.queryProductDetails(any()) } returns
            ProductDetailsResult(okResult, productDetails.toList())
    }

    private fun givenPurchaseSheetOpens() {
        givenProducts(productDetails(premium.value))
        every { activityProvider.foregroundActivity() } returns mockk<ComponentActivity>()
        every { billingClient.launchBillingFlow(any(), any()) } returns okResult
    }

    private fun answerSheet(
        code: Int = BillingResponseCode.OK,
    ) {
        gateway.onPurchasesUpdated(result(code), listOf(mockk<Purchase>()))
    }

    @Before
    fun setUp() {
        mockkStatic("com.android.billingclient.api.BillingClientKotlinKt")
        every { paramsFactory.createBillingClient(any(), any()) } returns billingClient
        every { billingClient.isReady } returns true
        coEvery { billingClient.queryPurchasesAsync(any()) } returns PurchasesResult(okResult, emptyList())
        every { failureMapper.toFailure(any(), any(), any()) } returns unavailable
        every { purchaseDataMapper.toStorePurchases(any()) } returns storePurchases
        gateway = PlayStoreGateway(
            context = context,
            activityProvider = activityProvider,
            paramsFactory = paramsFactory,
            signatureVerifier = signatureVerifier,
            purchaseDataMapper = purchaseDataMapper,
            offerDataMapper = offerDataMapper,
            failureMapper = failureMapper,
            dispatcherProvider = TestDispatcherProvider(),
        )
    }

    @After
    fun tearDown() {
        unmockkStatic("com.android.billingclient.api.BillingClientKotlinKt")
    }

    @Test
    fun `Given a ready client When the purchases are queried Then they are mapped`() = runTest {
        assertThat(gateway.queryPurchases()).isEqualTo(Answer.Success(storePurchases))
    }

    @Test
    fun `Given the query answers an error code When queried Then it is the mapped failure`() = runTest {
        coEvery { billingClient.queryPurchasesAsync(any()) } returns
            PurchasesResult(result(BillingResponseCode.NETWORK_ERROR), emptyList())

        assertThat(gateway.queryPurchases()).isEqualTo(Answer.Failure(unavailable))
        verify { failureMapper.toFailure(BillingResponseCode.NETWORK_ERROR, "debug", any()) }
    }

    @Test
    fun `Given the SDK throws a RuntimeException on a query When queried Then it is an unknown failure`() = runTest {
        coEvery { billingClient.queryPurchasesAsync(any()) } throws IllegalStateException("sdk")

        val answer = gateway.queryPurchases()

        assertThat((answer as Answer.Failure).value).isInstanceOf(Failure.Unknown::class.java)
    }

    @Test
    fun `Given the SDK throws on startConnection When queried Then it is an unknown failure`() = runTest {
        every { billingClient.isReady } returns false
        every { billingClient.startConnection(any()) } throws RuntimeException("sdk")

        val answer = gateway.queryPurchases()

        assertThat((answer as Answer.Failure).value).isInstanceOf(Failure.Unknown::class.java)
    }

    @Test
    fun `Given a cancellation thrown while connecting When queried Then it is rethrown not returned`() = runTest {
        every { billingClient.isReady } returns false
        every { billingClient.startConnection(any()) } throws CancellationException("cancelled")

        val outcome = runCatching { gateway.queryPurchases() }

        assertThat(outcome.exceptionOrNull()).isInstanceOf(CancellationException::class.java)
    }

    @Test
    fun `Given a cancellation thrown by a query When queried Then it is rethrown not returned`() = runTest {
        coEvery { billingClient.queryPurchasesAsync(any()) } throws CancellationException("cancelled")

        val outcome = runCatching { gateway.queryPurchases() }

        assertThat(outcome.exceptionOrNull()).isInstanceOf(CancellationException::class.java)
    }

    @Test
    fun `Given the caller is cancelled during startConnection When queried Then the call is cancelled`() = runTest {
        every { billingClient.isReady } returns false
        every { billingClient.startConnection(capture(stateListener)) } returns Unit
        val call = async { gateway.queryPurchases() }
        runCurrent()

        call.cancelAndJoin()
        stateListener.captured.onBillingSetupFinished(okResult)

        assertThat(call.isCancelled).isTrue()
        coVerify(exactly = 0) { billingClient.queryPurchasesAsync(any()) }
    }

    @Test
    fun `Given a not ready client When the connection succeeds Then billing is available and the query runs`() =
        runTest {
            every { billingClient.isReady } returns false
            every { billingClient.startConnection(capture(stateListener)) } answers {
                stateListener.captured.onBillingSetupFinished(okResult)
            }

            assertThat(gateway.queryPurchases()).isEqualTo(Answer.Success(storePurchases))
            gateway.observeAvailability().test { assertThat(awaitItem()).isEqualTo(Answer.Success(true)) }
        }

    @Test
    fun `Given Play answers BILLING_UNAVAILABLE When connecting Then billing becomes unavailable`() = runTest {
        every { billingClient.isReady } returns false
        every { billingClient.startConnection(capture(stateListener)) } answers {
            stateListener.captured.onBillingSetupFinished(result(BillingResponseCode.BILLING_UNAVAILABLE))
        }

        val answer = gateway.queryPurchases()

        assertThat(answer).isInstanceOf(Answer.Failure::class.java)
        gateway.observeAvailability().test { assertThat(awaitItem()).isEqualTo(Answer.Success(false)) }
    }

    @Test
    fun `Given billing was unavailable When a later connection succeeds Then it is available again`() = runTest {
        every { billingClient.isReady } returns false
        var code = BillingResponseCode.BILLING_UNAVAILABLE
        every { billingClient.startConnection(capture(stateListener)) } answers {
            stateListener.captured.onBillingSetupFinished(result(code))
        }
        gateway.queryPurchases()
        code = BillingResponseCode.OK

        gateway.queryPurchases()

        gateway.observeAvailability().test { assertThat(awaitItem()).isEqualTo(Answer.Success(true)) }
    }

    @Test
    fun `Given no purchase flow When Play reports an update Then it is emitted to the observers`() = runTest {
        gateway.observePurchaseUpdates().test {
            answerSheet()

            assertThat(awaitItem()).isEqualTo(Answer.Success(Unit))
        }
    }

    @Test
    fun `Given no purchase flow When Play reports a failed update Then the failure is emitted`() = runTest {
        gateway.observePurchaseUpdates().test {
            gateway.onPurchasesUpdated(result(BillingResponseCode.ERROR), null)

            assertThat(awaitItem()).isEqualTo(Answer.Failure(unavailable))
        }
    }

    @Test
    fun `Given a purchase flow in progress When Play reports an update Then the flow gets it not the observers`() =
        runTest {
            givenPurchaseSheetOpens()

            gateway.observePurchaseUpdates().test {
                val purchase = async { gateway.launchPurchase(premium) }
                runCurrent()
                answerSheet()

                assertThat(purchase.await()).isEqualTo(Answer.Success(Unit))
                expectNoEvents()
            }
        }

    @Test
    fun `Given the sheet has answered When another update arrives Then it reaches the observers`() = runTest {
        givenPurchaseSheetOpens()

        gateway.observePurchaseUpdates().test {
            val purchase = async { gateway.launchPurchase(premium) }
            runCurrent()
            answerSheet(BillingResponseCode.USER_CANCELED)
            answerSheet()

            assertThat(awaitItem()).isEqualTo(Answer.Success(Unit))
            assertThat(purchase.await()).isEqualTo(Answer.Failure(unavailable))
            expectNoEvents()
        }
    }

    @Test
    fun `Given a purchase flow that ended When Play reports an update Then it reaches the observers`() = runTest {
        givenPurchaseSheetOpens()
        val purchase = async { gateway.launchPurchase(premium) }
        runCurrent()
        answerSheet()
        purchase.await()

        gateway.observePurchaseUpdates().test {
            answerSheet()

            assertThat(awaitItem()).isEqualTo(Answer.Success(Unit))
        }
    }

    @Test
    fun `Given no foreground activity When the purchase is launched Then it is a failure`() = runTest {
        givenProducts(productDetails(premium.value))
        every { activityProvider.foregroundActivity() } returns null

        val answer = gateway.launchPurchase(premium)

        assertThat((answer as Answer.Failure).value).isInstanceOf(Failure.ResourceNotFound::class.java)
        verify(exactly = 0) { billingClient.launchBillingFlow(any(), any()) }
    }

    @Test
    fun `Given Play only has one product When the other is bought Then it is Unavailable`() = runTest {
        givenProducts(productDetails(premium.value))

        val answer = gateway.launchPurchase(premiumEarly)

        assertThat((answer as Answer.Failure).value).isInstanceOf(BillingFailure.Unavailable::class.java)
        verify(exactly = 0) { billingClient.launchBillingFlow(any(), any()) }
    }

    @Test
    fun `Given Play has no premium product When the offers are queried Then it is Unavailable`() = runTest {
        givenProducts()

        val answer = gateway.queryOffers()

        assertThat((answer as Answer.Failure).value).isInstanceOf(BillingFailure.Unavailable::class.java)
    }

    @Test
    fun `Given Play has both premium products When the offers are queried Then both offers are returned`() = runTest {
        val regular = productDetails(premium.value)
        val early = productDetails(premiumEarly.value)
        val regularOffer = PremiumOffer(premium, "4,99 €", 4_990_000L, "EUR")
        val earlyOffer = PremiumOffer(premiumEarly, "1,99 €", 1_990_000L, "EUR")
        givenProducts(regular, early)
        every { offerDataMapper.toPremiumOffer(regular) } returns regularOffer
        every { offerDataMapper.toPremiumOffer(early) } returns earlyOffer

        assertThat(gateway.queryOffers()).isEqualTo(Answer.Success(listOf(regularOffer, earlyOffer)))
    }

    @Test
    fun `Given a ready client When a token is acknowledged Then it succeeds`() = runTest {
        coEvery { billingClient.acknowledgePurchase(any()) } returns okResult

        assertThat(gateway.acknowledgePurchase(PurchaseToken("t"))).isEqualTo(Answer.Success(Unit))
    }
}
