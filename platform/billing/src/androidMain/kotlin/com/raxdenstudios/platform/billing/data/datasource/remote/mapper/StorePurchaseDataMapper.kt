package com.raxdenstudios.platform.billing.data.datasource.remote.mapper

import com.android.billingclient.api.Purchase
import com.raxdenstudios.platform.billing.data.security.PurchaseSignatureVerifier
import com.raxdenstudios.platform.billing.data.security.SignatureCheck
import com.raxdenstudios.platform.billing.domain.model.PremiumPurchase
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.billing.domain.model.PurchaseNotJudgedReason
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.store.StorePurchase
import timber.log.Timber

/**
 * Gives a verdict on each Play [Purchase] of a Premium product. The signature is checked first and then the state, so a
 * false purchase is always [StorePurchase.Rejected], whatever state it claims. Purchases of other products are left
 * out. Every purchase that is not verified is logged.
 */
internal interface StorePurchaseDataMapper {

    /** One [StorePurchase] per Premium purchase of [purchases], in the order of Play. */
    fun toStorePurchases(
        purchases: List<Purchase>,
    ): List<StorePurchase>
}

internal class StorePurchaseDataMapperImpl(
    private val productIds: Set<ProductId>,
    private val signatureVerifier: PurchaseSignatureVerifier,
) : StorePurchaseDataMapper {

    override fun toStorePurchases(
        purchases: List<Purchase>,
    ): List<StorePurchase> = purchases.mapNotNull { purchase ->
        toPremiumProductId(purchase)?.let { productId -> toStorePurchase(purchase, productId) }
    }

    /** The first Premium product of [purchase]: one Play purchase can list several products. */
    private fun toPremiumProductId(
        purchase: Purchase,
    ): ProductId? = purchase.products.map(::ProductId).firstOrNull { productId -> productId in productIds }

    private fun toStorePurchase(
        purchase: Purchase,
        productId: ProductId,
    ): StorePurchase = when (val check = signatureVerifier.check(purchase.originalJson, purchase.signature)) {
        SignatureCheck.Valid -> toGenuinePurchase(purchase, productId)

        SignatureCheck.Invalid -> {
            Timber.e("A purchase of '${productId.value}' was rejected: its signature is wrong")
            StorePurchase.Rejected(productId, PurchaseToken(purchase.purchaseToken))
        }

        is SignatureCheck.Unavailable -> toNotJudged(productId, check.reason)
    }

    private fun toGenuinePurchase(
        purchase: Purchase,
        productId: ProductId,
    ): StorePurchase {
        val state = toState(purchase.purchaseState)
            ?: return toNotJudged(productId, PurchaseNotJudgedReason.UnknownState)
        return StorePurchase.Verified(
            PremiumPurchase(
                productId = productId,
                token = PurchaseToken(purchase.purchaseToken),
                state = state,
                isAcknowledged = purchase.isAcknowledged,
                purchasedAtMillis = purchase.purchaseTime.takeIf { millis -> millis > 0L },
            ),
        )
    }

    private fun toNotJudged(
        productId: ProductId,
        reason: PurchaseNotJudgedReason,
    ): StorePurchase {
        Timber.e("A purchase of '${productId.value}' could not be judged: $reason")
        return StorePurchase.NotJudged(productId, reason)
    }

    private fun toState(
        purchaseState: Int,
    ): PremiumPurchase.State? = when (purchaseState) {
        Purchase.PurchaseState.PURCHASED -> PremiumPurchase.State.Purchased
        Purchase.PurchaseState.PENDING -> PremiumPurchase.State.Pending
        else -> null
    }
}
