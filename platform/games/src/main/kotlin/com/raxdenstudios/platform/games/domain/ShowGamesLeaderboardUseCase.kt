package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboard

/**
 * Opens the Play Games screen of one leaderboard and returns when it is closed, on the view of its
 * [GamesLeaderboard.timeSpan]. Signing out from it leaves the session signed out. [GamesFailure.NotSignedIn] without a
 * signed-in player, `Failure.ResourceNotFound` when no activity is resumed to open it from, and an unknown failure when
 * another Play Games screen is open or the SDK call threw. Every board at once: [ShowGamesLeaderboardsUseCase].
 */
interface ShowGamesLeaderboardUseCase : SuspendUseCase<ShowGamesLeaderboardUseCase.Params, Unit> {

    /** @property leaderboard The board whose Play Games screen opens. */
    data class Params(
        val leaderboard: GamesLeaderboard,
    )
}

internal class ShowGamesLeaderboardUseCaseImpl(
    private val gamesRepository: GamesRepository,
) : ShowGamesLeaderboardUseCase {

    override suspend fun invoke(
        params: ShowGamesLeaderboardUseCase.Params,
    ): Answer<Unit, Failure> = gamesRepository.showLeaderboard(params.leaderboard)
}
