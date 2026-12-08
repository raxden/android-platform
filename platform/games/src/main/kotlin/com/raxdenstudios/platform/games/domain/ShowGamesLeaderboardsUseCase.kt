package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesFailure

/**
 * Opens the Play Games screen with every leaderboard of the game and returns when it is closed; signing out from it
 * leaves the session signed out. [GamesFailure.NotSignedIn] without a signed-in player, `Failure.ResourceNotFound`
 * when no activity is resumed to open it from, and an unknown failure when another Play Games screen is open or the
 * SDK call threw.
 */
interface ShowGamesLeaderboardsUseCase : SuspendUseCase<ShowGamesLeaderboardsUseCase.Params, Unit> {

    data object Params
}

internal class ShowGamesLeaderboardsUseCaseImpl(
    private val gamesRepository: GamesRepository,
) : ShowGamesLeaderboardsUseCase {

    override suspend fun invoke(
        params: ShowGamesLeaderboardsUseCase.Params,
    ): Answer<Unit, Failure> = gamesRepository.showLeaderboards()
}
