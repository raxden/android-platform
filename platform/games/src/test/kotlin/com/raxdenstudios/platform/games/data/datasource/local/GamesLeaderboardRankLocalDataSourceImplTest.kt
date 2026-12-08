package com.raxdenstudios.platform.games.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboardRank
import com.raxdenstudios.platform.games.domain.model.GamesPlayerId
import com.raxdenstudios.platform.games.domain.model.TestGamesLeaderboard
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class GamesLeaderboardRankLocalDataSourceImplTest {

    private val player1 = GamesPlayerId("player-1")
    private val player2 = GamesPlayerId("player-2")
    private val cached = CachedGamesLeaderboardRank(
        rank = GamesLeaderboardRank(rank = 3, scoreCount = 30),
        loadedAtMillis = 10L,
    )

    private lateinit var dataSource: GamesLeaderboardRankLocalDataSourceImpl

    @Before
    fun setUp() {
        dataSource = GamesLeaderboardRankLocalDataSourceImpl()
    }

    @Test
    fun `Given a new data source When a rank is read Then it is null`() = runTest {
        assertEquals(Answer.Success(null), dataSource.getRank(player1, TestGamesLeaderboard.DAILY_CLASSIC))
    }

    @Test
    fun `Given a stored rank When it is read Then it is returned`() = runTest {
        dataSource.putRank(player1, TestGamesLeaderboard.DAILY_CLASSIC, cached)

        assertEquals(Answer.Success(cached), dataSource.getRank(player1, TestGamesLeaderboard.DAILY_CLASSIC))
    }

    @Test
    fun `Given a stored null rank When it is read Then the cached entry with no rank is returned`() = runTest {
        val noRank = CachedGamesLeaderboardRank(rank = null, loadedAtMillis = 5L)
        dataSource.putRank(player1, TestGamesLeaderboard.DAILY_CLASSIC, noRank)

        assertEquals(Answer.Success(noRank), dataSource.getRank(player1, TestGamesLeaderboard.DAILY_CLASSIC))
    }

    @Test
    fun `Given ranks of two players and two boards When read Then each is kept apart`() = runTest {
        val other = cached.copy(loadedAtMillis = 99L)
        dataSource.putRank(player1, TestGamesLeaderboard.DAILY_CLASSIC, cached)
        dataSource.putRank(player2, TestGamesLeaderboard.DAILY_CLASSIC, other)

        assertEquals(Answer.Success(cached), dataSource.getRank(player1, TestGamesLeaderboard.DAILY_CLASSIC))
        assertEquals(Answer.Success(other), dataSource.getRank(player2, TestGamesLeaderboard.DAILY_CLASSIC))
        assertEquals(Answer.Success(null), dataSource.getRank(player1, TestGamesLeaderboard.DAILY_LINKS))
    }

    @Test
    fun `Given a stored rank When it is stored again Then the latest replaces it`() = runTest {
        val newer = cached.copy(loadedAtMillis = 50L)
        dataSource.putRank(player1, TestGamesLeaderboard.DAILY_CLASSIC, cached)
        dataSource.putRank(player1, TestGamesLeaderboard.DAILY_CLASSIC, newer)

        assertEquals(Answer.Success(newer), dataSource.getRank(player1, TestGamesLeaderboard.DAILY_CLASSIC))
    }

    @Test
    fun `Given ranks of every player When a board is cleared Then only that board loses its ranks`() = runTest {
        dataSource.putRank(player1, TestGamesLeaderboard.DAILY_CLASSIC, cached)
        dataSource.putRank(player2, TestGamesLeaderboard.DAILY_CLASSIC, cached)
        dataSource.putRank(player1, TestGamesLeaderboard.DAILY_LINKS, cached)

        assertEquals(Answer.Success(Unit), dataSource.clearRanks(TestGamesLeaderboard.DAILY_CLASSIC))

        assertEquals(Answer.Success(null), dataSource.getRank(player1, TestGamesLeaderboard.DAILY_CLASSIC))
        assertEquals(Answer.Success(null), dataSource.getRank(player2, TestGamesLeaderboard.DAILY_CLASSIC))
        assertEquals(Answer.Success(cached), dataSource.getRank(player1, TestGamesLeaderboard.DAILY_LINKS))
    }
}
