package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * "Restore purchases", asked by the user: reads the purchases of the store account again and stores the result, with
 * the rules of [SyncPurchasesUseCase]. [PremiumState.NotOwned] means that there was nothing to restore. A failure means
 * that the store could not be asked, or that a purchase could not be judged; the stored Premium is unchanged.
 *
 * ## Usage
 *
 * ```kotlin
 * restorePurchases(RestorePurchasesUseCase.Params).fold(
 *     onSuccess = { state -> onPremiumState(state) },
 *     onFailure = { failure -> showRestoreError(failure) },
 * )
 * ```
 */
interface RestorePurchasesUseCase : SuspendUseCase<RestorePurchasesUseCase.Params, PremiumState> {

    data object Params
}

internal class RestorePurchasesUseCaseImpl(
    private val syncPurchasesUseCase: SyncPurchasesUseCase,
) : RestorePurchasesUseCase {

    override suspend fun invoke(
        params: RestorePurchasesUseCase.Params,
    ): Answer<PremiumState, Failure> = syncPurchasesUseCase(SyncPurchasesUseCase.Params)
}
