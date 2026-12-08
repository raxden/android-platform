package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesLeaderboardsRepository
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboard
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboardRank

/**
 * Where the signed-in player stands today on a Play Games leaderboard: the rank among the public scores of its daily
 * view, `null` when the player has no score there yet (Play Games' day ends at midnight Pacific time, not at local
 * midnight) or Play Games does not know it. Cheap to call on every screen opening: the rank is kept in memory for
 * 5 minutes per player and board, and read again after a score is sent to the board. [GamesFailure.NotSignedIn]
 * without a signed-in player, [Failure.ResourceNotFound] without an attached activity when the rank is not kept in
 * memory; any other failure means Play Games could not be read.
 */
interface GetGamesLeaderboardRankUseCase :
    SuspendUseCase<GetGamesLeaderboardRankUseCase.Params, GamesLeaderboardRank?> {

    /** @property leaderboard The board whose daily rank is read. */
    data class Params(
        val leaderboard: GamesLeaderboard,
    )
}

internal class GetGamesLeaderboardRankUseCaseImpl(
    private val gamesLeaderboardsRepository: GamesLeaderboardsRepository,
) : GetGamesLeaderboardRankUseCase {

    override suspend fun invoke(
        params: GetGamesLeaderboardRankUseCase.Params,
    ): Answer<GamesLeaderboardRank?, Failure> = gamesLeaderboardsRepository.getDailyRank(params.leaderboard)
}
