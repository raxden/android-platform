package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesLeaderboardsRepository
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboard

/**
 * Sends a score of the signed-in player to a Play Games leaderboard and waits for Play Games to store it. Which scores
 * qualify is the caller's rule; Play Games keeps the best score of each view, so sending a worse or equal one again is
 * harmless. A stored score also clears the cached daily rank of its board, so the next
 * [GetGamesLeaderboardRankUseCase] reads it again. [GamesFailure.NotSignedIn] without a signed-in player (also once the
 * app disabled Play Games with [DisableGamesUseCase]), [Failure.ResourceNotFound] without an attached activity (see
 * [ObserveGamesActivityAttachedUseCase]); any other failure means Play Games did not store it (e.g. no network).
 */
interface SubmitGamesScoreUseCase : SuspendUseCase<SubmitGamesScoreUseCase.Params, Unit> {

    /**
     * @property leaderboard The board the score goes to.
     * @property score In the board's unit, as set in Play Console (for example milliseconds or points).
     */
    data class Params(
        val leaderboard: GamesLeaderboard,
        val score: Long,
    )
}

internal class SubmitGamesScoreUseCaseImpl(
    private val gamesLeaderboardsRepository: GamesLeaderboardsRepository,
) : SubmitGamesScoreUseCase {

    override suspend fun invoke(
        params: SubmitGamesScoreUseCase.Params,
    ): Answer<Unit, Failure> = gamesLeaderboardsRepository.submitScore(params.leaderboard, params.score)
}
