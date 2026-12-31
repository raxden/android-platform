package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow

/**
 * Whether a purchase started by [PurchasePremiumUseCase] is in progress in this process: `true` from before the
 * purchase sheet opens until the sync that follows it has ended, also with a failure or a cancellation. Emits at once
 * and on every change; a new process starts with `false`.
 *
 * Use it to wait for the stored result of a purchase before deciding anything from the Premium state. For example, an
 * ads consent form waits until it is `false`, so a buyer does not see it while Premium is being stored.
 *
 * ## Usage
 *
 * ```kotlin
 * observePremiumPurchaseInProgress(ObservePremiumPurchaseInProgressUseCase.Params)
 *     .first { answer -> answer.getValueOrDefault(false).not() }
 * ```
 */
interface ObservePremiumPurchaseInProgressUseCase :
    FlowUseCase<ObservePremiumPurchaseInProgressUseCase.Params, Boolean> {

    data object Params
}

internal class ObservePremiumPurchaseInProgressUseCaseImpl(
    private val premiumRepository: PremiumRepository,
) : ObservePremiumPurchaseInProgressUseCase {

    override fun invoke(
        params: ObservePremiumPurchaseInProgressUseCase.Params,
    ): Flow<Answer<Boolean, Failure>> = premiumRepository.observePurchaseInProgress()
}
