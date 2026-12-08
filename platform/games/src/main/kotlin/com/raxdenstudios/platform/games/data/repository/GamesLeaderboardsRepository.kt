package com.raxdenstudios.platform.games.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrDefault
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.datasource.local.CachedGamesLeaderboardRank
import com.raxdenstudios.platform.games.data.datasource.local.GamesLeaderboardRankLocalDataSource
import com.raxdenstudios.platform.games.data.datasource.local.GamesSessionLocalDataSource
import com.raxdenstudios.platform.games.data.datasource.remote.PlayGamesDataSource
import com.raxdenstudios.platform.games.data.provider.GamesLeaderboardIdProvider
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboard
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboardRank
import com.raxdenstudios.platform.games.domain.model.GamesPlayer
import com.raxdenstudios.platform.games.domain.model.GamesSession
import java.time.Clock

/**
 * The Play Games leaderboards of the signed-in player: scores sent to them and the player's daily rank. Every call
 * needs a [GamesSession.SignedIn] session and fails with [GamesFailure.NotSignedIn] otherwise, without calling the
 * SDK: once the app disables Play Games the session is never signed in, so its kill switch covers leaderboards too.
 * Without an attached activity the SDK calls fail with [Failure.ResourceNotFound].
 */
internal interface GamesLeaderboardsRepository {

    /**
     * Sends [score] to [leaderboard] and waits for Play Games to store it. Play Games keeps the best score of each
     * view, so a worse or equal one changes nothing. A score sent clears the cached ranks of [leaderboard].
     */
    suspend fun submitScore(
        leaderboard: GamesLeaderboard,
        score: Long,
    ): Answer<Unit, Failure>

    /**
     * The signed-in player's rank on the public daily view of [leaderboard], `null` when the player has no score there
     * today (in Play Games' day, which ends at midnight Pacific time) or Play Games does not know the rank or the
     * number of scores. Read from Play Games at most once every 5 minutes per player and leaderboard (kept in memory),
     * and again after a score is sent to it.
     */
    suspend fun getDailyRank(
        leaderboard: GamesLeaderboard,
    ): Answer<GamesLeaderboardRank?, Failure>
}

internal class GamesLeaderboardsRepositoryImpl(
    private val sessionLocalDataSource: GamesSessionLocalDataSource,
    private val rankLocalDataSource: GamesLeaderboardRankLocalDataSource,
    private val playGamesDataSource: PlayGamesDataSource,
    private val leaderboardIdProvider: GamesLeaderboardIdProvider,
    private val clock: Clock,
) : GamesLeaderboardsRepository {

    override suspend fun submitScore(
        leaderboard: GamesLeaderboard,
        score: Long,
    ): Answer<Unit, Failure> = whenSignedIn {
        playGamesDataSource.submitScore(leaderboardIdProvider.getLeaderboardId(leaderboard), score)
            .coFlatMap { rankLocalDataSource.clearRanks(leaderboard) }
    }

    override suspend fun getDailyRank(
        leaderboard: GamesLeaderboard,
    ): Answer<GamesLeaderboardRank?, Failure> = whenSignedIn { player ->
        val now = clock.millis()
        val cached = rankLocalDataSource.getRank(player.id, leaderboard).getValueOrNull()
        if (cached != null && cached.isFresh(now)) {
            Answer.Success(cached.rank)
        } else {
            loadDailyRank(leaderboard).coFlatMap { rank -> store(player, leaderboard, rank, now) }
        }
    }

    /** The rank and then the number of scores; no second call when the player has no rank. */
    private suspend fun loadDailyRank(
        leaderboard: GamesLeaderboard,
    ): Answer<GamesLeaderboardRank?, Failure> {
        val leaderboardId = leaderboardIdProvider.getLeaderboardId(leaderboard)
        return playGamesDataSource.loadPlayerDailyRank(leaderboardId).coFlatMap { rank ->
            if (rank == null) {
                Answer.Success(null)
            } else {
                playGamesDataSource.loadDailyScoreCount(leaderboardId)
                    .then { scoreCount -> scoreCount?.let { count -> GamesLeaderboardRank(rank, count) } }
            }
        }
    }

    private suspend fun store(
        player: GamesPlayer,
        leaderboard: GamesLeaderboard,
        rank: GamesLeaderboardRank?,
        now: Long,
    ): Answer<GamesLeaderboardRank?, Failure> =
        rankLocalDataSource.putRank(player.id, leaderboard, CachedGamesLeaderboardRank(rank, now))
            .then { rank }

    /** Read less than [RANK_TTL_MILLIS] ago; a rank "read in the future" (the clock moved back) is read again. */
    private fun CachedGamesLeaderboardRank.isFresh(
        now: Long,
    ): Boolean = now - loadedAtMillis in 0 until RANK_TTL_MILLIS

    private suspend fun <T> whenSignedIn(
        block: suspend (GamesPlayer) -> Answer<T, Failure>,
    ): Answer<T, Failure> {
        val session = sessionLocalDataSource.getSession().getValueOrDefault(GamesSession.Unknown)
        return if (session is GamesSession.SignedIn) {
            block(session.player)
        } else {
            Answer.Failure(GamesFailure.NotSignedIn(NOT_SIGNED_IN))
        }
    }

    private companion object {
        const val NOT_SIGNED_IN = "No player is signed in to Play Games"
        const val RANK_TTL_MILLIS = 5 * 60 * 1_000L
    }
}
