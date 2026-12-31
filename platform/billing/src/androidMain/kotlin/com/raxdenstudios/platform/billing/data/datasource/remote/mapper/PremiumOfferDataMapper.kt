package com.raxdenstudios.platform.billing.data.datasource.remote.mapper

import com.android.billingclient.api.ProductDetails
import com.raxdenstudios.platform.billing.domain.model.PremiumOffer
import com.raxdenstudios.platform.billing.domain.model.ProductId

/** Maps the Play details of a Premium product to a [PremiumOffer]; `null` when it has no one-time offer. */
internal interface PremiumOfferDataMapper {

    fun toPremiumOffer(
        productDetails: ProductDetails,
    ): PremiumOffer?
}

internal class PremiumOfferDataMapperImpl : PremiumOfferDataMapper {

    override fun toPremiumOffer(
        productDetails: ProductDetails,
    ): PremiumOffer? = productDetails.oneTimePurchaseOfferDetails?.let { offer ->
        PremiumOffer(
            productId = ProductId(productDetails.productId),
            formattedPrice = offer.formattedPrice,
            priceAmountMicros = offer.priceAmountMicros,
            priceCurrencyCode = offer.priceCurrencyCode,
        )
    }
}
