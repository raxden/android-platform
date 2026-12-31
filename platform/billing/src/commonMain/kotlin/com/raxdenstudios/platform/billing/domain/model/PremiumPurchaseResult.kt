package com.raxdenstudios.platform.billing.domain.model

/**
 * How a purchase started by `PurchasePremiumUseCase` ended.
 *
 * @property state The state stored after the sheet: normally [PremiumState.Owned] or [PremiumState.Pending].
 * [PremiumState.NotOwned] when the store lists no purchase yet.
 * @property isRecovered `true` when nothing was bought: the store said that the account already had the product, and
 * the restore found Premium owned. The user was not charged.
 */
data class PremiumPurchaseResult(
    val state: PremiumState,
    val isRecovered: Boolean,
)
