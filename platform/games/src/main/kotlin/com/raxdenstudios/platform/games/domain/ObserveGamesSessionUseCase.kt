package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesSession
import kotlinx.coroutines.flow.Flow

/**
 * Observes the Play Games [GamesSession] of this process. Emits the current session at once and again after every
 * change, so the app can react to a sign-in, a sign-out or a kill switch without polling. It never emits a failure.
 */
interface ObserveGamesSessionUseCase : FlowUseCase<ObserveGamesSessionUseCase.Params, GamesSession> {

    data object Params
}

internal class ObserveGamesSessionUseCaseImpl(
    private val gamesRepository: GamesRepository,
) : ObserveGamesSessionUseCase {

    override fun invoke(
        params: ObserveGamesSessionUseCase.Params,
    ): Flow<Answer<GamesSession, Failure>> = gamesRepository.observeSession()
}
