package com.raxdenstudios.platform.billing.domain.model

import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * A Premium purchase whose result could not be stored after the purchase sheet closed, returned by
 * `PurchasePremiumUseCase`: the sheet ended with a purchase (the user may have been charged) or with "already owned",
 * and the sync or restore that follows failed with [failure]. The next sync picks the purchase up.
 *
 * Callers that react to the kind of failure (no network, for example) look at [failure], not at this wrapper.
 *
 * @property step Which step after the sheet failed.
 * @property failure What made that step fail.
 */
data class PremiumNotStoredFailure(
    val step: Step,
    val failure: Failure,
) : Failure {

    override val message: String
        get() = "The Premium purchase was not stored after the $step step: ${failure.message}"

    override val cause: Throwable?
        get() = failure.cause

    enum class Step {

        /** The store returned a purchase, but the sync that grants or stores it failed. The user may have paid. */
        Sync,

        /** The store said that Premium is already owned, but the restore that stores it failed. Nothing was charged. */
        Restore,
    }
}
