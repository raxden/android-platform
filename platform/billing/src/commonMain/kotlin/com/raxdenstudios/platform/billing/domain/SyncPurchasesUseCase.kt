package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.coroutines.SuspendLock
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PremiumPurchase
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.billing.domain.model.PurchaseNotJudgedReason
import com.raxdenstudios.platform.billing.store.StorePurchase
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Brings the stored Premium in line with the purchases the store knows. Run it when the app starts, when it comes back
 * to the foreground and on every update of [ObservePurchaseUpdatesUseCase]. The first rule that matches decides:
 *
 * 1. A verified and paid purchase grants Premium ([PremiumState.Owned]) and is acknowledged when it is not yet. A
 *    failed acknowledgement does not block Premium: it is tried again on the next sync. With several of them, the
 *    stored purchase stays the same while it is still listed and paid, and the earliest time of purchase is stored.
 * 2. While the stored Premium is owned, the sync fails and stores nothing, even next to a verified pending purchase,
 *    when a purchase could not be judged, or when **the stored purchase itself** is now rejected. That one passed the
 *    check when it was stored, so the licence key is wrong, not the purchase.
 * 3. A verified purchase waiting for its payment stores [PremiumState.Pending], which grants nothing.
 * 4. A purchase that could not be judged fails the sync and stores nothing, whatever is stored.
 * 5. No purchase, or only other purchases proven false, takes Premium away ([PremiumState.NotOwned]): it was refunded,
 *    revoked or never made.
 *
 * Rules 2 and 4 fail with [BillingFailure.UnknownPurchaseState] when the state of the purchase is unknown, and with
 * [BillingFailure.SignatureCheckUnavailable] when the licence key is blank, not valid or, for the stored purchase, not
 * the one that signed it.
 *
 * When the store cannot be asked (offline, no billing) the failure is returned and nothing is stored, so Premium still
 * works offline. A failure never grants Premium: it only keeps what was stored. The purchases rejected or not judged
 * are also reported in [ObserveBillingIssuesUseCase].
 *
 * Syncs never overlap in the process: the whole sequence (query, acknowledge, read what is stored, store) runs under
 * one lock. So an older query never overwrites the state a newer one stored, and two syncs do not acknowledge the same
 * purchase at once.
 *
 * ## Usage
 *
 * ```kotlin
 * syncPurchases(SyncPurchasesUseCase.Params).onFailure { failure -> Timber.w("Not synced: ${failure.message}") }
 * ```
 */
interface SyncPurchasesUseCase : SuspendUseCase<SyncPurchasesUseCase.Params, PremiumState> {

    data object Params
}

internal class SyncPurchasesUseCaseImpl(
    private val premiumRepository: PremiumRepository,
    private val syncLock: SuspendLock = PremiumSyncLock,
) : SyncPurchasesUseCase {

    override suspend fun invoke(
        params: SyncPurchasesUseCase.Params,
    ): Answer<PremiumState, Failure> = syncLock.withLock {
        premiumRepository.getPurchases().coFlatMap { purchases ->
            premiumRepository.getEntitlement().coFlatMap { stored -> applyPurchases(purchases, stored) }
        }
    }

    private suspend fun applyPurchases(
        purchases: List<StorePurchase>,
        stored: PremiumEntitlement,
    ): Answer<PremiumState, Failure> {
        val paid = purchases.verified(PremiumPurchase.State.Purchased)
        val pending = purchases.verified(PremiumPurchase.State.Pending).firstOrNull()
        val notJudged = purchases.firstNotNullOfOrNull { purchase -> purchase as? StorePurchase.NotJudged }
        val ownedFailure = if (stored.isOwned()) toOwnedFailure(purchases, notJudged, stored) else null
        return when {
            paid.isNotEmpty() -> grant(paid, stored)
            ownedFailure != null -> Answer.Failure(ownedFailure)
            pending != null -> store(PremiumEntitlement.Status.Pending, pending, PremiumState.Pending)
            notJudged != null -> Answer.Failure(toFailure(notJudged))
            else -> store(PremiumEntitlement.Status.NotOwned, null, PremiumState.NotOwned)
        }
    }

    private fun List<StorePurchase>.verified(
        state: PremiumPurchase.State,
    ): List<PremiumPurchase> = filterIsInstance<StorePurchase.Verified>()
        .map { item -> item.purchase }
        .filter { purchase -> purchase.state == state }

    private fun PremiumEntitlement.isOwned(): Boolean = status == PremiumEntitlement.Status.Owned

    /** Why the owned Premium cannot be taken away with [purchases], or `null` when it can. */
    private fun toOwnedFailure(
        purchases: List<StorePurchase>,
        notJudged: StorePurchase.NotJudged?,
        stored: PremiumEntitlement,
    ): BillingFailure? {
        val storedRejected = purchases.filterIsInstance<StorePurchase.Rejected>()
            .firstOrNull { purchase -> purchase.token == stored.token }
        return notJudged?.let(::toFailure) ?: storedRejected?.let { purchase ->
            BillingFailure.SignatureCheckUnavailable(
                "The stored purchase of '${purchase.productId.value}' no longer passes the check: wrong licence key?",
            )
        }
    }

    private suspend fun grant(
        paid: List<PremiumPurchase>,
        stored: PremiumEntitlement,
    ): Answer<PremiumState, Failure> {
        val first = paid.first()
        // The result is left out on purpose: Premium is granted anyway and the next sync acknowledges it again.
        if (!first.isAcknowledged) premiumRepository.acknowledgePurchase(first.token)
        // The stored purchase is kept while it is paid: its token is what tells a wrong licence key from a forgery.
        val kept = paid.firstOrNull { purchase -> stored.isOwned() && purchase.token == stored.token } ?: first
        val purchasedAtMillis = paid.mapNotNull { purchase -> purchase.purchasedAtMillis }.minOrNull()
        return store(
            status = PremiumEntitlement.Status.Owned,
            purchase = kept.copy(purchasedAtMillis = purchasedAtMillis),
            state = PremiumState.Owned,
        )
    }

    private suspend fun store(
        status: PremiumEntitlement.Status,
        purchase: PremiumPurchase?,
        state: PremiumState,
    ): Answer<PremiumState, Failure> =
        premiumRepository.saveEntitlement(status, purchase?.token, purchase?.purchasedAtMillis).then { state }

    private fun toFailure(
        purchase: StorePurchase.NotJudged,
    ): BillingFailure {
        val message = "A purchase of '${purchase.productId.value}' could not be judged: ${purchase.reason}"
        return when (purchase.reason) {
            PurchaseNotJudgedReason.MissingLicenseKey,
            PurchaseNotJudgedReason.InvalidLicenseKey,
            -> BillingFailure.SignatureCheckUnavailable(message)

            PurchaseNotJudgedReason.UnknownState -> BillingFailure.UnknownPurchaseState(message)
        }
    }
}
