package com.raxdenstudios.platform.billing.domain.model

/**
 * The price of one Premium product in the store country of the user, read from the store.
 *
 * @property formattedPrice Already formatted by the store for that country (`€4.99`, `US$4.99`). Show it as it is.
 * @property priceAmountMicros The raw price, for analytics: 1,000,000 micros are 1 unit of [priceCurrencyCode].
 * @property priceCurrencyCode The ISO 4217 code of the currency (`EUR`).
 */
data class PremiumOffer(
    val productId: ProductId,
    val formattedPrice: String,
    val priceAmountMicros: Long,
    val priceCurrencyCode: String,
)
