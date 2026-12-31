package com.raxdenstudios.platform.billing.domain.model

import kotlin.jvm.JvmInline

/**
 * A purchase of a Premium product known to the store and already verified: it is genuine and its [state] is known.
 *
 * @property token The id of the purchase in the store.
 * @property isAcknowledged Whether the store already knows that the app granted it.
 * @property purchasedAtMillis When it was bought, as the store says (epoch millis); `null` when the store gave no time.
 */
data class PremiumPurchase(
    val productId: ProductId,
    val token: PurchaseToken,
    val state: State,
    val isAcknowledged: Boolean,
    val purchasedAtMillis: Long? = null,
) {

    enum class State {

        /** Paid. Grants Premium; on Google Play it must be acknowledged within 3 days or it is refunded. */
        Purchased,

        /** Waiting for the payment. Grants nothing yet. */
        Pending,
    }
}

/** The id the store gives to one purchase: the purchase token of Google Play. */
@JvmInline
value class PurchaseToken(
    val value: String,
)
