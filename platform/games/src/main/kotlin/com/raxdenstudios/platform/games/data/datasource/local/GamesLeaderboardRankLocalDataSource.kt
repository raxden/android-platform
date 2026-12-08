package com.raxdenstudios.platform.games.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboard
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboardRank
import com.raxdenstudios.platform.games.domain.model.GamesPlayerId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * A daily rank read from Play Games, kept in memory.
 *
 * @property rank The rank read, `null` when the player had no score in the daily view (or Play Games did not know it).
 * @property loadedAtMillis Epoch millis when it was read.
 */
internal data class CachedGamesLeaderboardRank(
    val rank: GamesLeaderboardRank?,
    val loadedAtMillis: Long,
)

/**
 * The daily ranks read from Play Games in this process, by player and leaderboard ([GamesLeaderboard.key]), so opening
 * the same screen again does not read them again. Kept in memory only: a rank changes with every score submitted by
 * anyone.
 */
internal interface GamesLeaderboardRankLocalDataSource {

    /** The rank of [playerId] on [leaderboard] read last, `null` when it was never read (or was cleared). */
    suspend fun getRank(
        playerId: GamesPlayerId,
        leaderboard: GamesLeaderboard,
    ): Answer<CachedGamesLeaderboardRank?, Failure>

    /** Remembers [rank] as the rank of [playerId] on [leaderboard], replacing the one read before. */
    suspend fun putRank(
        playerId: GamesPlayerId,
        leaderboard: GamesLeaderboard,
        rank: CachedGamesLeaderboardRank,
    ): Answer<Unit, Failure>

    /** Forgets every rank read on [leaderboard], for any player (a score was just submitted to it). */
    suspend fun clearRanks(
        leaderboard: GamesLeaderboard,
    ): Answer<Unit, Failure>
}

internal class GamesLeaderboardRankLocalDataSourceImpl : GamesLeaderboardRankLocalDataSource {

    private val store = MutableStateFlow<Map<RankKey, CachedGamesLeaderboardRank>>(emptyMap())

    override suspend fun getRank(
        playerId: GamesPlayerId,
        leaderboard: GamesLeaderboard,
    ): Answer<CachedGamesLeaderboardRank?, Failure> = Answer.Success(store.value[RankKey(playerId, leaderboard.key)])

    override suspend fun putRank(
        playerId: GamesPlayerId,
        leaderboard: GamesLeaderboard,
        rank: CachedGamesLeaderboardRank,
    ): Answer<Unit, Failure> {
        store.update { ranks -> ranks + (RankKey(playerId, leaderboard.key) to rank) }
        return Answer.Success(Unit)
    }

    override suspend fun clearRanks(
        leaderboard: GamesLeaderboard,
    ): Answer<Unit, Failure> {
        store.update { ranks -> ranks.filterKeys { key -> key.leaderboardKey != leaderboard.key } }
        return Answer.Success(Unit)
    }

    /** Keyed by [GamesLeaderboard.key], so two instances of the same board share their rank. */
    private data class RankKey(
        val playerId: GamesPlayerId,
        val leaderboardKey: String,
    )
}
