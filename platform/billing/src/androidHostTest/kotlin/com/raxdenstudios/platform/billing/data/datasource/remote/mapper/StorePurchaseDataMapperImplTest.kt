package com.raxdenstudios.platform.billing.data.datasource.remote.mapper

import com.android.billingclient.api.Purchase
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.platform.billing.data.security.PurchaseSignatureVerifierImpl
import com.raxdenstudios.platform.billing.domain.model.PremiumPurchase
import com.raxdenstudios.platform.billing.domain.model.PurchaseNotJudgedReason
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.store.StorePurchase
import com.raxdenstudios.platform.billing.testing.PlaySignature
import com.raxdenstudios.platform.billing.testing.premium
import com.raxdenstudios.platform.billing.testing.premiumEarly
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** With real Play purchases, signed with a key pair of the test, and the real verifier. */
@RunWith(RobolectricTestRunner::class)
internal class StorePurchaseDataMapperImplTest {

    private val play = PlaySignature()

    private fun mapper(
        licenseKey: String = play.licenseKey,
        allowUnverifiedPurchases: Boolean = false,
    ) = StorePurchaseDataMapperImpl(
        productIds = setOf(premium, premiumEarly),
        signatureVerifier = PurchaseSignatureVerifierImpl(licenseKey, allowUnverifiedPurchases),
    )

    private fun purchase(
        vararg productIds: String,
        extra: String = "",
        signer: PlaySignature = play,
    ): Purchase {
        val ids = productIds.joinToString { productId -> "\"$productId\"" }
        val json = """{"productIds":[$ids],"purchaseToken":"token","purchaseTime":700,"acknowledged":true$extra}"""
        return Purchase(json, signer.sign(json))
    }

    /** The library never reports this state from the JSON, so the purchase is a mock over a real one. */
    private fun purchaseInUnknownState(
        signer: PlaySignature = play,
    ): Purchase {
        val real = purchase("premium", signer = signer)
        return mockk {
            every { products } returns real.products
            every { originalJson } returns real.originalJson
            every { signature } returns real.signature
            every { purchaseToken } returns real.purchaseToken
            every { purchaseState } returns Purchase.PurchaseState.UNSPECIFIED_STATE
        }
    }

    @Test
    fun `Given a signed and paid purchase When mapped Then it is verified with its data`() {
        assertThat(mapper().toStorePurchases(listOf(purchase("premium_early")))).containsExactly(
            StorePurchase.Verified(
                PremiumPurchase(
                    productId = premiumEarly,
                    token = PurchaseToken("token"),
                    state = PremiumPurchase.State.Purchased,
                    isAcknowledged = true,
                    purchasedAtMillis = 700L,
                ),
            ),
        )
    }

    @Test
    fun `Given a signed and pending purchase When mapped Then it is verified as pending`() {
        val purchases = mapper().toStorePurchases(listOf(purchase("premium", extra = ""","purchaseState":4""")))

        assertThat((purchases.single() as StorePurchase.Verified).purchase.state)
            .isEqualTo(PremiumPurchase.State.Pending)
    }

    @Test
    fun `Given a purchase of other product When mapped Then it is left out for every key`() {
        val purchases = listOf(purchase("coins"))

        assertThat(mapper().toStorePurchases(purchases)).isEmpty()
        assertThat(mapper(licenseKey = "").toStorePurchases(purchases)).isEmpty()
    }

    @Test
    fun `Given a purchase of several products When mapped Then it is of the Premium one`() {
        val purchases = mapper().toStorePurchases(listOf(purchase("coins", "premium")))

        assertThat((purchases.single() as StorePurchase.Verified).purchase.productId).isEqualTo(premium)
    }

    @Test
    fun `Given a purchase signed by other key When mapped Then it is rejected whatever its state`() {
        val forger = PlaySignature()
        val purchases = listOf(purchase("premium", signer = forger), purchaseInUnknownState(signer = forger))

        assertThat(mapper().toStorePurchases(purchases))
            .containsExactly(
                StorePurchase.Rejected(premium, PurchaseToken("token")),
                StorePurchase.Rejected(premium, PurchaseToken("token")),
            )
    }

    @Test
    fun `Given a signed purchase in an unknown state When mapped Then it is not judged`() {
        assertThat(mapper().toStorePurchases(listOf(purchaseInUnknownState())))
            .containsExactly(StorePurchase.NotJudged(premium, PurchaseNotJudgedReason.UnknownState))
    }

    @Test
    fun `Given a blank key When mapped Then the purchase is not judged unless it is allowed`() {
        val purchases = listOf(purchase("premium"))

        assertThat(mapper(licenseKey = "").toStorePurchases(purchases))
            .containsExactly(StorePurchase.NotJudged(premium, PurchaseNotJudgedReason.MissingLicenseKey))
        assertThat(mapper(licenseKey = "", allowUnverifiedPurchases = true).toStorePurchases(purchases).single())
            .isInstanceOf(StorePurchase.Verified::class.java)
    }

    @Test
    fun `Given a malformed key When mapped Then the purchase is not judged although it is allowed`() {
        assertThat(mapper("malformed", allowUnverifiedPurchases = true).toStorePurchases(listOf(purchase("premium"))))
            .containsExactly(StorePurchase.NotJudged(premium, PurchaseNotJudgedReason.InvalidLicenseKey))
    }

    @Test
    fun `Given a purchase with no purchase time When mapped Then its time is unknown`() {
        val json = """{"productIds":["premium"],"purchaseToken":"token","acknowledged":true}"""

        val purchases = mapper().toStorePurchases(listOf(Purchase(json, play.sign(json))))

        assertThat((purchases.single() as StorePurchase.Verified).purchase.purchasedAtMillis).isNull()
    }

    @Test
    fun `Given a purchase not acknowledged When mapped Then it says so`() {
        val json = """{"productIds":["premium"],"purchaseToken":"token","purchaseTime":700,"acknowledged":false}"""

        val purchases = mapper().toStorePurchases(listOf(Purchase(json, play.sign(json))))

        assertThat((purchases.single() as StorePurchase.Verified).purchase.isAcknowledged).isFalse()
    }

    @Test
    fun `Given no purchases When mapped Then the result is empty for every key`() {
        assertThat(mapper().toStorePurchases(emptyList())).isEmpty()
        assertThat(mapper(licenseKey = "").toStorePurchases(emptyList())).isEmpty()
    }
}
