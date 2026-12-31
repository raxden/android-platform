package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumNotStoredFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumPurchaseResult
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Buys Premium with [Params.productId], one of the products of the `BillingConfig`: opens the purchase sheet over the
 * activity on screen and, when it closes with a purchase, runs [SyncPurchasesUseCase]. Returns the state that sync
 * stored.
 *
 * "Already owned" is not an error for the user: it becomes a restore, and the result says that the purchase was
 * recovered and nothing was charged ([PremiumPurchaseResult.isRecovered]). When that restore does not find Premium
 * owned, the state it found is returned with `isRecovered = false`.
 *
 * Failures:
 * - Of the sheet itself, returned as they are; the stored Premium is unchanged. [BillingFailure.UserCancelled]: show
 *   nothing. [BillingFailure.Unavailable]: the store does not have the product.
 *   [BillingFailure.SignatureCheckUnavailable]: the app has no usable licence key, so the sheet was not opened.
 *   [Failure.ResourceNotFound]: there is no activity on screen.
 * - After the sheet, wrapped in a [PremiumNotStoredFailure]. With [PremiumNotStoredFailure.Step.Sync] **the user may
 *   have been charged**: never say "you were not charged". The next sync picks the purchase up.
 *
 * While it runs, from before the sheet opens until the result is stored, the purchase is "in progress"
 * ([ObservePremiumPurchaseInProgressUseCase]). That always ends, also with a failure or when the caller is cancelled.
 *
 * ## Usage
 *
 * ```kotlin
 * purchasePremium(PurchasePremiumUseCase.Params(ProductId("premium"))).fold(
 *     onSuccess = { result -> if (result.isRecovered) onRecovered() else onPremiumState(result.state) },
 *     onFailure = { failure ->
 *         when (failure) {
 *             is BillingFailure.UserCancelled -> Unit
 *             is PremiumNotStoredFailure -> showNotStoredYet(failure.step)
 *             else -> showPurchaseError(failure)
 *         }
 *     },
 * )
 * ```
 */
interface PurchasePremiumUseCase : SuspendUseCase<PurchasePremiumUseCase.Params, PremiumPurchaseResult> {

    data class Params(
        val productId: ProductId,
    )
}

internal class PurchasePremiumUseCaseImpl(
    private val premiumRepository: PremiumRepository,
    private val syncPurchasesUseCase: SyncPurchasesUseCase,
    private val restorePurchasesUseCase: RestorePurchasesUseCase,
) : PurchasePremiumUseCase {

    override suspend fun invoke(
        params: PurchasePremiumUseCase.Params,
    ): Answer<PremiumPurchaseResult, Failure> {
        premiumRepository.startPurchase()
        return try {
            purchaseAndStore(params.productId)
        } finally {
            // NonCancellable: a cancelled caller must still end the purchase, or whoever waits for it waits forever.
            withContext(NonCancellable) { premiumRepository.finishPurchase() }
        }
    }

    private suspend fun purchaseAndStore(
        productId: ProductId,
    ): Answer<PremiumPurchaseResult, Failure> = when (val purchase = premiumRepository.purchasePremium(productId)) {
        is Answer.Success -> syncPurchase()
        is Answer.Failure -> if (purchase.value is BillingFailure.AlreadyOwned) restoreOwned() else purchase
    }

    private suspend fun syncPurchase(): Answer<PremiumPurchaseResult, Failure> =
        syncPurchasesUseCase(SyncPurchasesUseCase.Params)
            .then { state -> PremiumPurchaseResult(state = state, isRecovered = false) }
            .thenFailure { failure -> PremiumNotStoredFailure(PremiumNotStoredFailure.Step.Sync, failure) }

    private suspend fun restoreOwned(): Answer<PremiumPurchaseResult, Failure> =
        restorePurchasesUseCase(RestorePurchasesUseCase.Params)
            .then { state -> PremiumPurchaseResult(state = state, isRecovered = state == PremiumState.Owned) }
            .thenFailure { failure -> PremiumNotStoredFailure(PremiumNotStoredFailure.Step.Restore, failure) }
}
