package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow

/**
 * Emits when the store reports a change by itself, outside a purchase started by [PurchasePremiumUseCase]: a pending
 * payment that completed while the app runs, or a purchase whose screen was left before the sheet closed. It does not
 * say what changed: run [SyncPurchasesUseCase] on every emission, also on a failure. Emits only while collected, so
 * collect it for as long as the process lives.
 *
 * ## Usage
 *
 * ```kotlin
 * observePurchaseUpdates(ObservePurchaseUpdatesUseCase.Params)
 *     .collect { syncPurchases(SyncPurchasesUseCase.Params) }
 * ```
 */
interface ObservePurchaseUpdatesUseCase : FlowUseCase<ObservePurchaseUpdatesUseCase.Params, Unit> {

    data object Params
}

internal class ObservePurchaseUpdatesUseCaseImpl(
    private val premiumRepository: PremiumRepository,
) : ObservePurchaseUpdatesUseCase {

    override fun invoke(
        params: ObservePurchaseUpdatesUseCase.Params,
    ): Flow<Answer<Unit, Failure>> = premiumRepository.observePurchaseUpdates()
}
