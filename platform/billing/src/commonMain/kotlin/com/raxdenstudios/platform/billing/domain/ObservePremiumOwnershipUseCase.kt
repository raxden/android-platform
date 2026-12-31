package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PremiumOwnership
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Whether the user owns Premium and when it was bought, for the rules that depend on the date of the purchase.
 * Everything else asks [ObserveIsPremiumUseCase]. Both agree on who owns it: a pending payment and a stored state that
 * cannot be read count as [PremiumOwnership.NotOwned], so this never emits a failure. Emits at once and only when the
 * answer changes.
 *
 * ## Usage
 *
 * ```kotlin
 * val premium = observePremiumOwnership(ObservePremiumOwnershipUseCase.Params).first()
 *     .getValueOrDefault(PremiumOwnership.NotOwned)
 * val isEarlySupporter = premium.purchasedAtMillis?.let { boughtAt -> boughtAt < cutoffMillis }
 * ```
 */
interface ObservePremiumOwnershipUseCase : FlowUseCase<ObservePremiumOwnershipUseCase.Params, PremiumOwnership> {

    data object Params
}

internal class ObservePremiumOwnershipUseCaseImpl(
    private val premiumRepository: PremiumRepository,
) : ObservePremiumOwnershipUseCase {

    override fun invoke(
        params: ObservePremiumOwnershipUseCase.Params,
    ): Flow<Answer<PremiumOwnership, Failure>> = premiumRepository.observeEntitlement()
        .map { answer -> Answer.Success(toOwnership(answer.getValueOrNull())) }
        .distinctUntilChanged()

    private fun toOwnership(
        entitlement: PremiumEntitlement?,
    ): PremiumOwnership = if (entitlement?.status == PremiumEntitlement.Status.Owned) {
        PremiumOwnership(isOwned = true, purchasedAtMillis = entitlement.purchasedAtMillis)
    } else {
        PremiumOwnership.NotOwned
    }
}
