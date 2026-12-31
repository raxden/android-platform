package com.raxdenstudios.platform.billing.store

import com.raxdenstudios.platform.billing.domain.model.PremiumPurchase
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.billing.domain.model.PurchaseNotJudgedReason
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken

/** One purchase listed by a [PremiumStoreGateway], with what the store could find out about it. */
sealed interface StorePurchase {

    /** The purchase is genuine, and it is paid or pending ([PremiumPurchase.state]). */
    data class Verified(
        val purchase: PremiumPurchase,
    ) : StorePurchase

    /**
     * The purchase [token] was checked and it is false. It grants nothing and counts as no purchase, unless [token] is
     * the one of the Premium already stored: that one was genuine, so Premium is kept.
     */
    data class Rejected(
        val productId: ProductId,
        val token: PurchaseToken,
    ) : StorePurchase

    /**
     * Nothing can be said about the purchase, because of [reason]. It grants nothing and takes nothing away. Never
     * leave such a purchase out of the list: the list would then say that there is no purchase.
     */
    data class NotJudged(
        val productId: ProductId,
        val reason: PurchaseNotJudgedReason,
    ) : StorePurchase
}
