package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesSession
import kotlinx.coroutines.flow.Flow

/** The Play Games session of this process; emits the current one at once and again after every change. */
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
