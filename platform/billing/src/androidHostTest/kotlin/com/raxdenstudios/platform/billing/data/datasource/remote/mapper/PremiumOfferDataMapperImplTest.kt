package com.raxdenstudios.platform.billing.data.datasource.remote.mapper

import com.android.billingclient.api.ProductDetails
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.platform.billing.domain.model.PremiumOffer
import com.raxdenstudios.platform.billing.testing.premium
import com.raxdenstudios.platform.billing.testing.premiumEarly
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

internal class PremiumOfferDataMapperImplTest {

    private val mapper = PremiumOfferDataMapperImpl()

    private val offerDetails: ProductDetails.OneTimePurchaseOfferDetails = mockk {
        every { formattedPrice } returns "4,99 €"
        every { priceAmountMicros } returns 4_990_000L
        every { priceCurrencyCode } returns "EUR"
    }

    private fun productDetails(
        id: String,
        offer: ProductDetails.OneTimePurchaseOfferDetails?,
    ): ProductDetails = mockk {
        every { productId } returns id
        every { oneTimePurchaseOfferDetails } returns offer
    }

    @Test
    fun `Given product details with a one-time offer When mapped Then the offer carries its product and price`() {
        val offer = mapper.toPremiumOffer(productDetails(id = premium.value, offer = offerDetails))

        assertThat(offer).isEqualTo(PremiumOffer(premium, "4,99 €", 4_990_000L, "EUR"))
    }

    @Test
    fun `Given another Premium product When mapped Then the offer carries its id`() {
        val offer = mapper.toPremiumOffer(productDetails(id = premiumEarly.value, offer = offerDetails))

        assertThat(offer?.productId).isEqualTo(premiumEarly)
    }

    @Test
    fun `Given product details without a one-time offer When mapped Then there is no offer`() {
        assertThat(mapper.toPremiumOffer(productDetails(id = premium.value, offer = null))).isNull()
    }
}
