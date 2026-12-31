package com.raxdenstudios.platform.billing

import com.raxdenstudios.platform.billing.domain.model.ProductId

/**
 * What the library needs to know about the app.
 *
 * @property productIds Every one-time product that grants Premium, **also the ones no longer sold**. A product missing
 * here is ignored, so the users who bought it lose Premium in the next sync.
 * @property licenseKey The public licence key of the app: Base64, from Play Console > Monetization setup > Licensing.
 * It is not a secret. While it is blank or not a valid RSA key nobody can buy, and the Premium already stored is kept.
 * A valid key that is not the one of the app (a typo can make one) cannot be detected before a purchase: every purchase
 * looks false. Who already has Premium on the device keeps it, but new purchases are charged and rejected, and nothing
 * can be restored on a new install.
 * @property allowUnverifiedPurchases Accepts every purchase without checking it while [licenseKey] is blank, to try
 * purchases before the key exists. It changes nothing when there is a key, valid or not. Pass `BuildConfig.DEBUG` of
 * the app, never `true`: the library is published compiled for release, so it cannot tell a debug build by itself.
 * @throws IllegalArgumentException if [productIds] is empty or has a blank id.
 */
class BillingConfig(
    productIds: Set<ProductId>,
    val licenseKey: String,
    val allowUnverifiedPurchases: Boolean = false,
) {

    val productIds: Set<ProductId> = productIds.toSet()

    init {
        require(this.productIds.isNotEmpty()) { "productIds is empty: declare every product that grants Premium" }
        require(this.productIds.none { productId -> productId.value.isBlank() }) { "productIds has a blank id" }
    }
}
