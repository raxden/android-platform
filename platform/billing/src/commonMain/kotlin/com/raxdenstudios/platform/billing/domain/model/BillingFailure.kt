package com.raxdenstudios.platform.billing.domain.model

import com.raxdenstudios.platform.core.domain.model.Failure

/** Business failures of the store. `message` is for logs, never for the UI. */
sealed interface BillingFailure : Failure {

    /**
     * Billing cannot be used here: no Play Store, billing not supported on the device or for this account
     * (`BILLING_UNAVAILABLE`, `FEATURE_NOT_SUPPORTED`), the product cannot be bought now (`ITEM_UNAVAILABLE`), or the
     * product asked for does not exist in Play Console or in [com.raxdenstudios.platform.billing.BillingConfig].
     */
    data class Unavailable(
        override val message: String,
    ) : BillingFailure

    /** The user closed the purchase sheet. Show nothing. */
    data class UserCancelled(
        override val message: String,
    ) : BillingFailure

    /**
     * The store says that the product is already owned. `PurchasePremiumUseCase` never returns it: it restores the
     * purchase instead.
     */
    data class AlreadyOwned(
        override val message: String,
    ) : BillingFailure

    /** No network. The user can retry. */
    data class Network(
        override val message: String,
    ) : BillingFailure

    /** The store service is busy, timed out or disconnected. The user can retry. */
    data class ServiceUnavailable(
        override val message: String,
    ) : BillingFailure

    /**
     * Purchases cannot be verified because the licence key of the app is blank or not valid. A purchase is refused
     * before the sheet opens, so nobody is charged. A sync that finds a purchase fails with it and keeps the stored
     * Premium, so a paying user is never treated as refunded. A sync also fails with it when the purchase already
     * stored is now rejected, which means that the key is valid but not the one of the app.
     */
    data class SignatureCheckUnavailable(
        override val message: String,
    ) : BillingFailure

    /** A sync found a genuine purchase in a state the library does not know. The stored Premium is kept. */
    data class UnknownPurchaseState(
        override val message: String,
    ) : BillingFailure

    /** Any other error of the store, with its own [code] (`BillingResponseCode` in Google Play). */
    data class Unknown(
        val code: Int,
        override val message: String,
    ) : BillingFailure
}
