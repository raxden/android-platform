package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Whether the user owns Premium right now: the one rule for everything Premium grants. Only [PremiumState.Owned]
 * counts. A pending payment, a store that cannot be used and a stored state that cannot be read all count as not
 * owned, so this never emits a failure and callers keep working without Premium. Emits at once and only when the answer
 * changes.
 *
 * ## Usage
 *
 * ```kotlin
 * observeIsPremium(ObserveIsPremiumUseCase.Params).collect { answer ->
 *     answer.onSuccess { isPremium -> showAds(!isPremium) }
 * }
 * ```
 */
interface ObserveIsPremiumUseCase : FlowUseCase<ObserveIsPremiumUseCase.Params, Boolean> {

    data object Params
}

internal class ObserveIsPremiumUseCaseImpl(
    private val observePremiumUseCase: ObservePremiumUseCase,
) : ObserveIsPremiumUseCase {

    override fun invoke(
        params: ObserveIsPremiumUseCase.Params,
    ): Flow<Answer<Boolean, Failure>> = observePremiumUseCase(ObservePremiumUseCase.Params)
        .map { answer -> Answer.Success(answer.getValueOrNull() == PremiumState.Owned) }
        .distinctUntilChanged()
}
