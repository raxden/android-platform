package com.raxdenstudios.platform.games.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.datasource.local.CachedGamesLeaderboardRank
import com.raxdenstudios.platform.games.data.datasource.local.GamesLeaderboardRankLocalDataSource
import com.raxdenstudios.platform.games.data.datasource.local.GamesSessionLocalDataSource
import com.raxdenstudios.platform.games.data.datasource.remote.PlayGamesDataSource
import com.raxdenstudios.platform.games.data.provider.GamesLeaderboardIdProvider
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboardRank
import com.raxdenstudios.platform.games.domain.model.GamesPlayer
import com.raxdenstudios.platform.games.domain.model.GamesPlayerId
import com.raxdenstudios.platform.games.domain.model.GamesSession
import com.raxdenstudios.platform.games.domain.model.TestGamesLeaderboard
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock

internal class GamesLeaderboardsRepositoryImplTest {

    private val sessionLocalDataSource: GamesSessionLocalDataSource = mockk()
    private val rankLocalDataSource: GamesLeaderboardRankLocalDataSource = mockk()
    private val playGamesDataSource: PlayGamesDataSource = mockk()
    private val leaderboardIdProvider: GamesLeaderboardIdProvider = mockk()
    private val clock: Clock = mockk()

    private val leaderboard = TestGamesLeaderboard.DAILY_CLASSIC
    private val leaderboardId = "id-daily-classic-8"
    private val player = GamesPlayer.mock
    private val rank = GamesLeaderboardRank(rank = 3, scoreCount = 30)

    private lateinit var repository: GamesLeaderboardsRepositoryImpl

    @Before
    fun setUp() {
        every { leaderboardIdProvider.getLeaderboardId(any()) } returns leaderboardId
        every { clock.millis() } returns NOW
        givenSession(GamesSession.SignedIn(player))
        givenCached(null)
        coEvery { rankLocalDataSource.putRank(any(), any(), any()) } returns Answer.Success(Unit)
        coEvery { rankLocalDataSource.clearRanks(any()) } returns Answer.Success(Unit)
        coEvery { playGamesDataSource.submitScore(any(), any()) } returns Answer.Success(Unit)
        coEvery { playGamesDataSource.loadPlayerDailyRank(any()) } returns Answer.Success(rank.rank)
        coEvery { playGamesDataSource.loadDailyScoreCount(any()) } returns Answer.Success(rank.scoreCount)
        repository = GamesLeaderboardsRepositoryImpl(
            sessionLocalDataSource,
            rankLocalDataSource,
            playGamesDataSource,
            leaderboardIdProvider,
            clock,
        )
    }

    private fun givenSession(
        session: GamesSession,
    ) {
        coEvery { sessionLocalDataSource.getSession() } returns Answer.Success(session)
    }

    private fun givenCached(
        cached: CachedGamesLeaderboardRank?,
        playerId: GamesPlayerId = player.id,
    ) {
        coEvery { rankLocalDataSource.getRank(playerId, any()) } returns Answer.Success(cached)
    }

    private fun notSignedInSessions() = listOf(
        GamesSession.Unknown,
        GamesSession.SignedOut,
        GamesSession.Unavailable(GamesSession.Unavailable.Reason.DISABLED),
    )

    @Test
    fun `Given a session that is not signed in When a score is submitted Then NotSignedIn, SDK untouched`() = runTest {
        notSignedInSessions().forEach { session ->
            givenSession(session)

            val result = repository.submitScore(leaderboard, 10_000L)

            assertTrue((result as Answer.Failure).value is GamesFailure.NotSignedIn)
        }
        coVerify(exactly = 0) { playGamesDataSource.submitScore(any(), any()) }
        coVerify(exactly = 0) { rankLocalDataSource.clearRanks(any()) }
    }

    @Test
    fun `Given a session that is not signed in When the rank is read Then NotSignedIn, SDK untouched`() = runTest {
        notSignedInSessions().forEach { session ->
            givenSession(session)

            val result = repository.getDailyRank(leaderboard)

            assertTrue((result as Answer.Failure).value is GamesFailure.NotSignedIn)
        }
        coVerify(exactly = 0) { playGamesDataSource.loadPlayerDailyRank(any()) }
        coVerify(exactly = 0) { playGamesDataSource.loadDailyScoreCount(any()) }
        coVerify(exactly = 0) { rankLocalDataSource.getRank(any(), any()) }
    }

    @Test
    fun `Given the session cannot be read When a score is submitted Then NotSignedIn is returned`() = runTest {
        coEvery { sessionLocalDataSource.getSession() } returns Answer.Failure(Failure.Unknown("db"))

        val result = repository.submitScore(leaderboard, 10_000L)

        assertTrue((result as Answer.Failure).value is GamesFailure.NotSignedIn)
        coVerify(exactly = 0) { playGamesDataSource.submitScore(any(), any()) }
    }

    @Test
    fun `Given a signed in player When a score is submitted Then it is sent to the board id and its ranks cleared`() =
        runTest {
            val result = repository.submitScore(leaderboard, 10_000L)

            assertEquals(Answer.Success(Unit), result)
            coVerify(exactly = 1) { playGamesDataSource.submitScore(leaderboardId, 10_000L) }
            coVerify(exactly = 1) { rankLocalDataSource.clearRanks(leaderboard) }
        }

    @Test
    fun `Given the submission fails When a score is submitted Then the failure is returned and the cache kept`() =
        runTest {
            val failure = Answer.Failure(Failure.Unknown("net"))
            coEvery { playGamesDataSource.submitScore(any(), any()) } returns failure

            val result = repository.submitScore(leaderboard, 10_000L)

            assertEquals(failure, result)
            coVerify(exactly = 0) { rankLocalDataSource.clearRanks(any()) }
        }

    @Test
    fun `Given a rank read within the TTL When the rank is read Then the cached one is returned without the SDK`() =
        runTest {
            givenCached(CachedGamesLeaderboardRank(rank, loadedAtMillis = NOW - FOUR_MINUTES))

            val result = repository.getDailyRank(leaderboard)

            assertEquals(Answer.Success(rank), result)
            coVerify(exactly = 0) { playGamesDataSource.loadPlayerDailyRank(any()) }
            coVerify(exactly = 0) { playGamesDataSource.loadDailyScoreCount(any()) }
            coVerify(exactly = 0) { rankLocalDataSource.putRank(any(), any(), any()) }
        }

    @Test
    fun `Given a cached null rank within the TTL When the rank is read Then null is returned without the SDK`() =
        runTest {
            givenCached(CachedGamesLeaderboardRank(rank = null, loadedAtMillis = NOW))

            val result = repository.getDailyRank(leaderboard)

            assertEquals(Answer.Success(null), result)
            coVerify(exactly = 0) { playGamesDataSource.loadPlayerDailyRank(any()) }
        }

    @Test
    fun `Given a rank read five minutes ago When the rank is read Then it is read again and cached`() = runTest {
        givenCached(CachedGamesLeaderboardRank(GamesLeaderboardRank(1, 1), loadedAtMillis = NOW - FIVE_MINUTES))

        val result = repository.getDailyRank(leaderboard)

        assertEquals(Answer.Success(rank), result)
        coVerify(exactly = 1) { playGamesDataSource.loadPlayerDailyRank(leaderboardId) }
        coVerify(exactly = 1) { playGamesDataSource.loadDailyScoreCount(leaderboardId) }
        coVerify(exactly = 1) {
            rankLocalDataSource.putRank(player.id, leaderboard, CachedGamesLeaderboardRank(rank, NOW))
        }
    }

    @Test
    fun `Given a rank read after the clock now When the rank is read Then it is read again`() = runTest {
        givenCached(CachedGamesLeaderboardRank(GamesLeaderboardRank(1, 1), loadedAtMillis = NOW + 1))

        val result = repository.getDailyRank(leaderboard)

        assertEquals(Answer.Success(rank), result)
        coVerify(exactly = 1) { playGamesDataSource.loadPlayerDailyRank(leaderboardId) }
    }

    @Test
    fun `Given nothing cached When the rank is read Then the rank and the count are loaded and cached`() = runTest {
        val result = repository.getDailyRank(leaderboard)

        assertEquals(Answer.Success(rank), result)
        coVerify(exactly = 1) {
            rankLocalDataSource.putRank(player.id, leaderboard, CachedGamesLeaderboardRank(rank, NOW))
        }
    }

    @Test
    fun `Given the player has no rank When the rank is read Then null is cached and the count is not read`() = runTest {
        coEvery { playGamesDataSource.loadPlayerDailyRank(any()) } returns Answer.Success(null)

        val result = repository.getDailyRank(leaderboard)

        assertEquals(Answer.Success(null), result)
        coVerify(exactly = 0) { playGamesDataSource.loadDailyScoreCount(any()) }
        coVerify(exactly = 1) {
            rankLocalDataSource.putRank(player.id, leaderboard, CachedGamesLeaderboardRank(null, NOW))
        }
    }

    @Test
    fun `Given Play Games does not know the count When the rank is read Then null is returned`() = runTest {
        coEvery { playGamesDataSource.loadDailyScoreCount(any()) } returns Answer.Success(null)

        val result = repository.getDailyRank(leaderboard)

        assertEquals(Answer.Success(null), result)
    }

    @Test
    fun `Given the rank read fails When the rank is read Then the failure is returned and nothing is cached`() =
        runTest {
            val failure = Answer.Failure(Failure.ResourceNotFound("no activity"))
            coEvery { playGamesDataSource.loadPlayerDailyRank(any()) } returns failure

            val result = repository.getDailyRank(leaderboard)

            assertEquals(failure, result)
            coVerify(exactly = 0) { rankLocalDataSource.putRank(any(), any(), any()) }
        }

    @Test
    fun `Given the count read fails When the rank is read Then the failure is returned and nothing is cached`() =
        runTest {
            val failure = Answer.Failure(Failure.Unknown("net"))
            coEvery { playGamesDataSource.loadDailyScoreCount(any()) } returns failure

            val result = repository.getDailyRank(leaderboard)

            assertEquals(failure, result)
            coVerify(exactly = 0) { rankLocalDataSource.putRank(any(), any(), any()) }
        }

    @Test
    fun `Given a rank cached for another player When the rank is read Then it is read for the signed in player`() =
        runTest {
            val other = GamesPlayer(GamesPlayerId("player-2"), "Other")
            givenSession(GamesSession.SignedIn(other))
            givenCached(CachedGamesLeaderboardRank(GamesLeaderboardRank(1, 1), NOW), playerId = player.id)
            givenCached(null, playerId = other.id)

            val result = repository.getDailyRank(leaderboard)

            assertEquals(Answer.Success(rank), result)
            coVerify(exactly = 1) { rankLocalDataSource.getRank(other.id, leaderboard) }
            coVerify(exactly = 1) { playGamesDataSource.loadPlayerDailyRank(leaderboardId) }
            coVerify(exactly = 1) {
                rankLocalDataSource.putRank(other.id, leaderboard, CachedGamesLeaderboardRank(rank, NOW))
            }
        }

    private companion object {
        const val NOW = 10_000_000L
        const val FOUR_MINUTES = 4 * 60 * 1_000L
        const val FIVE_MINUTES = 5 * 60 * 1_000L
    }
}
