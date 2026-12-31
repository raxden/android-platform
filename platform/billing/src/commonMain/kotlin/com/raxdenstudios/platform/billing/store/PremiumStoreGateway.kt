package com.raxdenstudios.platform.billing.store

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumOffer
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow

/**
 * The store that sells Premium. On Android the library binds Google Play; an app can bind its own implementation over
 * it, such as a fake store for debug builds. Apps do not call it: they use the use cases.
 *
 * It only knows the products of [com.raxdenstudios.platform.billing.BillingConfig]: purchases of other products are
 * never returned. It reports what the store says and stores nothing; what each answer grants or takes away is decided
 * above it. Expected errors are an [Answer.Failure], never an exception. When the caller is cancelled, the
 * `CancellationException` is rethrown.
 */
interface PremiumStoreGateway {

    /** Whether the store can be used on this device. Emits at once and on every change. */
    fun observeAvailability(): Flow<Answer<Boolean, Failure>>

    /**
     * Emits when the store reports a change outside a purchase started by [launchPurchase]: a pending payment that
     * completed, or a purchase whose caller left before it ended. It does not say what changed: [queryPurchases] does.
     * Emits only while collected; nothing is replayed.
     */
    fun observePurchaseUpdates(): Flow<Answer<Unit, Failure>>

    /** One offer per product with a price; [BillingFailure.Unavailable] when no product has one. */
    suspend fun queryOffers(): Answer<List<PremiumOffer>, Failure>

    /**
     * Shows the purchase sheet of [productId] and suspends until it closes. A success means that the store took the
     * order, paid or pending, so the user may have been charged. The result is read with [queryPurchases].
     *
     * Fails with [BillingFailure.UserCancelled] when the user closes the sheet, [BillingFailure.AlreadyOwned] when the
     * account has the product, [BillingFailure.Unavailable] when the store does not have it, and
     * [BillingFailure.SignatureCheckUnavailable], before the sheet opens, when the purchase could not be verified
     * later.
     */
    suspend fun launchPurchase(
        productId: ProductId,
    ): Answer<Unit, Failure>

    /**
     * Every purchase of the account, each one with the verdict of the store ([StorePurchase]).
     *
     * **An empty list takes Premium away.** It states that the store was asked, answered, and the account neither owns
     * a product nor has a payment pending. So:
     * - when the store could not be asked, return an [Answer.Failure];
     * - when a purchase is listed but nothing can be said about it, return [StorePurchase.NotJudged];
     * - when a payment is pending, return it as `Pending`, even if the list of the store leaves pending payments out,
     *   as StoreKit does. Such an implementation has to remember the pending purchase by itself.
     */
    suspend fun queryPurchases(): Answer<List<StorePurchase>, Failure>

    /** Tells the store that the purchase [token] was granted. Google Play refunds it after 3 days without this. */
    suspend fun acknowledgePurchase(
        token: PurchaseToken,
    ): Answer<Unit, Failure>
}
