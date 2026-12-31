package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.combine
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Whether the user has Premium, from what is stored on the device, so it works offline and before the store answers.
 * Emits at once and on every change. Owned and pending win over the availability of the store: Premium is only
 * [PremiumState.Unavailable] when nothing is owned or pending and the store cannot be used on the device.
 *
 * ## Usage
 *
 * ```kotlin
 * observePremium(ObservePremiumUseCase.Params).collect { answer ->
 *     answer.fold(
 *         onSuccess = { state -> render(state) },
 *         onFailure = { failure -> Timber.w(failure.message) },
 *     )
 * }
 * ```
 */
interface ObservePremiumUseCase : FlowUseCase<ObservePremiumUseCase.Params, PremiumState> {

    data object Params
}

internal class ObservePremiumUseCaseImpl(
    private val premiumRepository: PremiumRepository,
) : ObservePremiumUseCase {

    override fun invoke(
        params: ObservePremiumUseCase.Params,
    ): Flow<Answer<PremiumState, Failure>> = combine(
        premiumRepository.observeEntitlement(),
        premiumRepository.observeBillingAvailability(),
    ) { entitlement, isBillingAvailable ->
        entitlement.combine(isBillingAvailable) { value, isAvailable -> toPremiumState(value, isAvailable) }
    }.distinctUntilChanged()

    private fun toPremiumState(
        entitlement: PremiumEntitlement,
        isBillingAvailable: Boolean,
    ): PremiumState = when (entitlement.status) {
        PremiumEntitlement.Status.Owned -> PremiumState.Owned

        PremiumEntitlement.Status.Pending -> PremiumState.Pending

        PremiumEntitlement.Status.NotOwned -> if (isBillingAvailable) {
            PremiumState.NotOwned
        } else {
            PremiumState.Unavailable
        }
    }
}
