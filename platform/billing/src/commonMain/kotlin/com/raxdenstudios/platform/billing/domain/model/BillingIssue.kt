package com.raxdenstudios.platform.billing.domain.model

import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Something that went wrong with a purchase inside a sync, for diagnostics only (analytics of the app). It never
 * carries a purchase token, an order id or anything else that identifies the user.
 */
sealed interface BillingIssue {

    /**
     * A paid purchase could not be acknowledged because of [failure]. Premium is granted anyway and the next sync tries
     * again, but Google Play refunds a purchase that is not acknowledged within 3 days.
     */
    data class AcknowledgeFailed(
        val failure: Failure,
    ) : BillingIssue

    /**
     * A purchase of [productId] was dropped because its signature was checked and is wrong. It grants nothing.
     * When it is the purchase of the Premium already stored, Premium is kept and the licence key is probably wrong.
     */
    data class PurchaseRejected(
        val productId: ProductId,
    ) : BillingIssue

    /**
     * A purchase of [productId] could not be judged for [reason]. It grants nothing, but it is not proven false: when
     * no other purchase decides, the stored Premium is kept. A key reason means that the app is badly configured.
     */
    data class PurchaseNotJudged(
        val productId: ProductId,
        val reason: PurchaseNotJudgedReason,
    ) : BillingIssue
}
