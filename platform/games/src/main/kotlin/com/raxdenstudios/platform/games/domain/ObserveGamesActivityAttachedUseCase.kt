package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import kotlinx.coroutines.flow.Flow

/**
 * Whether Play Games has an activity to run its calls from (every Play Games Services v2 client is created from one).
 * Emits the current value at once and again on every change: `false` from the moment the attached activity is
 * destroyed until the next one is attached, as across a recreation. A call made meanwhile fails with
 * [Failure.ResourceNotFound]; this lets the caller send it again once an activity is back.
 */
interface ObserveGamesActivityAttachedUseCase : FlowUseCase<ObserveGamesActivityAttachedUseCase.Params, Boolean> {

    data object Params
}

internal class ObserveGamesActivityAttachedUseCaseImpl(
    private val gamesRepository: GamesRepository,
) : ObserveGamesActivityAttachedUseCase {

    override fun invoke(
        params: ObserveGamesActivityAttachedUseCase.Params,
    ): Flow<Answer<Boolean, Failure>> = gamesRepository.observeActivityAttached()
}
