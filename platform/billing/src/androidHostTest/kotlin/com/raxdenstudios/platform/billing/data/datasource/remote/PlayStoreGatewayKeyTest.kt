package com.raxdenstudios.platform.billing.data.datasource.remote

import android.content.Context
import com.android.billingclient.api.BillingClient
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.BillingFailureMapperImpl
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.PremiumOfferDataMapperImpl
import com.raxdenstudios.platform.billing.data.security.PurchaseSignatureVerifierImpl
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.testing.PlaySignature
import com.raxdenstudios.platform.billing.testing.premium
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Whether a purchase reaches Google Play, for each licence key. */
@RunWith(RobolectricTestRunner::class)
internal class PlayStoreGatewayKeyTest {

    private val context: Context = mockk { every { applicationContext } returns this }
    private val billingClient: BillingClient = mockk {
        every { isReady } returns false
        every { startConnection(any()) } throws IllegalStateException("Play was contacted")
    }
    private val paramsFactory: BillingParamsFactory = mockk(relaxed = true) {
        every { createBillingClient(any(), any()) } returns billingClient
    }

    private suspend fun launchPurchase(
        licenseKey: String,
        allowUnverifiedPurchases: Boolean,
    ) = PlayStoreGateway(
        context = context,
        activityProvider = mockk(),
        paramsFactory = paramsFactory,
        signatureVerifier = PurchaseSignatureVerifierImpl(licenseKey, allowUnverifiedPurchases),
        purchaseDataMapper = mockk(),
        offerDataMapper = PremiumOfferDataMapperImpl(),
        failureMapper = BillingFailureMapperImpl(),
        dispatcherProvider = TestDispatcherProvider(),
    ).launchPurchase(premium)

    @Test
    fun `Given no usable key When a purchase is launched Then it is refused before contacting Play`() = runTest {
        val answers = listOf(
            launchPurchase(licenseKey = "", allowUnverifiedPurchases = false),
            launchPurchase(licenseKey = "malformed", allowUnverifiedPurchases = false),
            launchPurchase(licenseKey = "malformed", allowUnverifiedPurchases = true),
        )

        answers.forEach { answer ->
            assertThat((answer as Answer.Failure).value)
                .isInstanceOf(BillingFailure.SignatureCheckUnavailable::class.java)
        }
        verify(exactly = 0) { paramsFactory.createBillingClient(any(), any()) }
    }

    @Test
    fun `Given a usable key or a blank one that is allowed When a purchase is launched Then Play is contacted`() =
        runTest {
            launchPurchase(licenseKey = PlaySignature().licenseKey, allowUnverifiedPurchases = false)
            launchPurchase(licenseKey = "", allowUnverifiedPurchases = true)

            verify(exactly = 2) { billingClient.startConnection(any()) }
        }
}
