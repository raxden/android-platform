package com.raxdenstudios.platform.games.data.repository

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.datasource.local.GamesSessionLocalDataSource
import com.raxdenstudios.platform.games.data.datasource.remote.PlayGamesDataSource
import com.raxdenstudios.platform.games.data.datasource.remote.PlayGamesScreenResult
import com.raxdenstudios.platform.games.data.provider.GamesLeaderboardIdProvider
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboard
import com.raxdenstudios.platform.games.domain.model.GamesPlayer
import com.raxdenstudios.platform.games.domain.model.GamesSession
import com.raxdenstudios.platform.games.domain.model.GamesTimeSpan
import com.raxdenstudios.platform.games.domain.model.TestGamesLeaderboard
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class GamesRepositoryImplTest {

    private val sessionLocalDataSource: GamesSessionLocalDataSource = mockk()
    private val playGamesDataSource: PlayGamesDataSource = mockk()
    private val leaderboardIdProvider: GamesLeaderboardIdProvider = mockk()
    private val signedIn = GamesSession.SignedIn(GamesPlayer.mock)

    private lateinit var repository: GamesRepositoryImpl

    @Before
    fun setUp() {
        coEvery { sessionLocalDataSource.updateSession(any()) } returns Answer.Success(Unit)
        every { leaderboardIdProvider.getLeaderboardId(any()) } answers { "id-${firstArg<GamesLeaderboard>().key}" }
        repository = GamesRepositoryImpl(sessionLocalDataSource, playGamesDataSource, leaderboardIdProvider)
    }

    private fun givenSession(
        session: GamesSession,
    ) {
        coEvery { sessionLocalDataSource.getSession() } returns Answer.Success(session)
    }

    @Test
    fun `Given the local data source emits When observed Then the session is forwarded`() = runTest {
        every { sessionLocalDataSource.observeSession() } returns flowOf(Answer.Success(signedIn))

        repository.observeSession().test {
            assertEquals(Answer.Success(signedIn), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given the data source emits When the activity is observed Then its values are forwarded`() = runTest {
        every { playGamesDataSource.observeActivityAttached() } returns
            flowOf(Answer.Success(false), Answer.Success(true))

        repository.observeActivityAttached().test {
            assertEquals(Answer.Success(false), awaitItem())
            assertEquals(Answer.Success(true), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given Play services is missing When refreshed Then the session is unavailable with NO_PLAY_SERVICES`() =
        runTest {
            coEvery { playGamesDataSource.initialize() } returns Answer.Failure(GamesFailure.Unavailable("no gms"))
            val expected = GamesSession.Unavailable(GamesSession.Unavailable.Reason.NO_PLAY_SERVICES)

            assertEquals(Answer.Success(expected), repository.refreshSession())
            coVerify { sessionLocalDataSource.updateSession(expected) }
            coVerify(exactly = 0) { playGamesDataSource.isAuthenticated() }
        }

    @Test
    fun `Given the SDK fails to start When refreshed Then the session is unavailable with ERROR`() = runTest {
        coEvery { playGamesDataSource.initialize() } returns Answer.Failure(Failure.Unknown("boom"))
        val expected = GamesSession.Unavailable(GamesSession.Unavailable.Reason.ERROR)

        assertEquals(Answer.Success(expected), repository.refreshSession())
        coVerify { sessionLocalDataSource.updateSession(expected) }
    }

    @Test
    fun `Given the player is authenticated When refreshed Then the session is signed in`() = runTest {
        coEvery { playGamesDataSource.initialize() } returns Answer.Success(Unit)
        coEvery { playGamesDataSource.isAuthenticated() } returns Answer.Success(true)
        coEvery { playGamesDataSource.getCurrentPlayer() } returns Answer.Success(GamesPlayer.mock)

        assertEquals(Answer.Success(signedIn), repository.refreshSession())
        coVerify { sessionLocalDataSource.updateSession(signedIn) }
    }

    @Test
    fun `Given the player cannot be read after authenticating When refreshed Then the failure is returned unstored`() =
        runTest {
            val failure = Answer.Failure(Failure.Unknown("player"))
            coEvery { playGamesDataSource.initialize() } returns Answer.Success(Unit)
            coEvery { playGamesDataSource.isAuthenticated() } returns Answer.Success(true)
            coEvery { playGamesDataSource.getCurrentPlayer() } returns failure

            assertEquals(failure, repository.refreshSession())
            coVerify(exactly = 0) { sessionLocalDataSource.updateSession(any()) }
        }

    @Test
    fun `Given the player is not authenticated When refreshed Then the session is signed out`() = runTest {
        coEvery { playGamesDataSource.initialize() } returns Answer.Success(Unit)
        coEvery { playGamesDataSource.isAuthenticated() } returns Answer.Success(false)

        assertEquals(Answer.Success(GamesSession.SignedOut), repository.refreshSession())
        coVerify { sessionLocalDataSource.updateSession(GamesSession.SignedOut) }
    }

    @Test
    fun `Given the authentication check fails When refreshed Then the session is signed out`() = runTest {
        coEvery { playGamesDataSource.initialize() } returns Answer.Success(Unit)
        coEvery { playGamesDataSource.isAuthenticated() } returns Answer.Failure(Failure.Unknown("check"))

        assertEquals(Answer.Success(GamesSession.SignedOut), repository.refreshSession())
        coVerify { sessionLocalDataSource.updateSession(GamesSession.SignedOut) }
    }

    @Test
    fun `Given there is no activity When refreshed Then the failure is returned and the session is left as it was`() =
        runTest {
            val failure = Answer.Failure(Failure.ResourceNotFound("no activity"))
            coEvery { playGamesDataSource.initialize() } returns Answer.Success(Unit)
            coEvery { playGamesDataSource.isAuthenticated() } returns failure

            assertEquals(failure, repository.refreshSession())
            coVerify(exactly = 0) { sessionLocalDataSource.updateSession(any()) }
        }

    @Test
    fun `When disabled Then the session is stored as unavailable with DISABLED`() = runTest {
        val expected = GamesSession.Unavailable(GamesSession.Unavailable.Reason.DISABLED)

        assertEquals(Answer.Success(expected), repository.disable())
        coVerify { sessionLocalDataSource.updateSession(expected) }
        coVerify(exactly = 0) { playGamesDataSource.initialize() }
    }

    @Test
    fun `Given a signed in session When signing in Then the session is returned as is`() = runTest {
        givenSession(signedIn)

        assertEquals(Answer.Success(signedIn), repository.signIn())
        coVerify(exactly = 0) { playGamesDataSource.signIn() }
    }

    @Test
    fun `Given an unavailable session When signing in Then it fails with Unavailable`() = runTest {
        givenSession(GamesSession.Unavailable(GamesSession.Unavailable.Reason.DISABLED))

        val result = repository.signIn()

        assertEquals(true, (result as Answer.Failure).value is GamesFailure.Unavailable)
        coVerify(exactly = 0) { playGamesDataSource.signIn() }
    }

    @Test
    fun `Given a signed out session When the player signs in Then the session is signed in`() = runTest {
        givenSession(GamesSession.SignedOut)
        coEvery { playGamesDataSource.signIn() } returns Answer.Success(true)
        coEvery { playGamesDataSource.getCurrentPlayer() } returns Answer.Success(GamesPlayer.mock)

        assertEquals(Answer.Success(signedIn), repository.signIn())
        coVerify { sessionLocalDataSource.updateSession(signedIn) }
    }

    @Test
    fun `Given a signed out session When the player closes the sign-in Then the session is signed out`() = runTest {
        givenSession(GamesSession.SignedOut)
        coEvery { playGamesDataSource.signIn() } returns Answer.Success(false)

        assertEquals(Answer.Success(GamesSession.SignedOut), repository.signIn())
        coVerify { sessionLocalDataSource.updateSession(GamesSession.SignedOut) }
    }

    @Test
    fun `Given an unknown session When signing in Then it fails with Unavailable and stores nothing`() = runTest {
        givenSession(GamesSession.Unknown)

        val result = repository.signIn()

        assertEquals(true, (result as Answer.Failure).value is GamesFailure.Unavailable)
        coVerify(exactly = 0) { playGamesDataSource.signIn() }
        coVerify(exactly = 0) { sessionLocalDataSource.updateSession(any()) }
    }

    @Test
    fun `Given the sign-in fails When signing in Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("sign in"))
        givenSession(GamesSession.SignedOut)
        coEvery { playGamesDataSource.signIn() } returns failure

        assertEquals(failure, repository.signIn())
        coVerify(exactly = 0) { sessionLocalDataSource.updateSession(any()) }
    }

    @Test
    fun `Given no signed in player When showing achievements Then it fails with NotSignedIn`() = runTest {
        givenSession(GamesSession.SignedOut)

        val result = repository.showAchievements()

        assertEquals(true, (result as Answer.Failure).value is GamesFailure.NotSignedIn)
        coVerify(exactly = 0) { playGamesDataSource.showAchievements() }
    }

    @Test
    fun `Given no signed in player When showing leaderboards Then it fails with NotSignedIn`() = runTest {
        givenSession(GamesSession.Unknown)

        val result = repository.showLeaderboards()

        assertEquals(true, (result as Answer.Failure).value is GamesFailure.NotSignedIn)
        coVerify(exactly = 0) { playGamesDataSource.showLeaderboards() }
    }

    @Test
    fun `Given a signed in player When the achievements screen is closed Then the session is unchanged`() = runTest {
        givenSession(signedIn)
        coEvery { playGamesDataSource.showAchievements() } returns Answer.Success(PlayGamesScreenResult.CLOSED)

        assertEquals(Answer.Success(Unit), repository.showAchievements())
        coVerify(exactly = 0) { sessionLocalDataSource.updateSession(any()) }
    }

    @Test
    fun `Given a signed in player When the achievements screen signs out Then the session is signed out`() = runTest {
        givenSession(signedIn)
        coEvery { playGamesDataSource.showAchievements() } returns Answer.Success(PlayGamesScreenResult.SIGNED_OUT)

        assertEquals(Answer.Success(Unit), repository.showAchievements())
        coVerify { sessionLocalDataSource.updateSession(GamesSession.SignedOut) }
    }

    @Test
    fun `Given a signed in player When the leaderboards screen is closed Then the session is unchanged`() = runTest {
        givenSession(signedIn)
        coEvery { playGamesDataSource.showLeaderboards() } returns Answer.Success(PlayGamesScreenResult.CLOSED)

        assertEquals(Answer.Success(Unit), repository.showLeaderboards())
        coVerify(exactly = 0) { sessionLocalDataSource.updateSession(any()) }
    }

    @Test
    fun `Given a signed in player When the leaderboards screen signs out Then the session is signed out`() = runTest {
        givenSession(signedIn)
        coEvery { playGamesDataSource.showLeaderboards() } returns Answer.Success(PlayGamesScreenResult.SIGNED_OUT)

        assertEquals(Answer.Success(Unit), repository.showLeaderboards())
        coVerify { sessionLocalDataSource.updateSession(GamesSession.SignedOut) }
    }

    @Test
    fun `Given the screen fails When showing achievements Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("screen"))
        givenSession(signedIn)
        coEvery { playGamesDataSource.showAchievements() } returns failure

        assertEquals(failure, repository.showAchievements())
    }

    @Test
    fun `Given no signed in player When showing a leaderboard Then it fails with NotSignedIn`() = runTest {
        givenSession(GamesSession.SignedOut)

        val result = repository.showLeaderboard(TestGamesLeaderboard.DAILY_CLASSIC)

        assertEquals(true, (result as Answer.Failure).value is GamesFailure.NotSignedIn)
        coVerify(exactly = 0) { playGamesDataSource.showLeaderboard(any(), any()) }
    }

    @Test
    fun `Given a daily board When it is shown Then its id is opened on the daily span`() = runTest {
        givenSession(signedIn)
        coEvery { playGamesDataSource.showLeaderboard(any(), any()) } returns
            Answer.Success(PlayGamesScreenResult.CLOSED)

        assertEquals(Answer.Success(Unit), repository.showLeaderboard(TestGamesLeaderboard.DAILY_LINKS))

        coVerify(exactly = 1) {
            playGamesDataSource.showLeaderboard("id-daily_links", GamesTimeSpan.DAILY)
        }
        coVerify(exactly = 0) { sessionLocalDataSource.updateSession(any()) }
    }

    @Test
    fun `Given a cumulative board When it is shown Then its id is opened on the all time span`() = runTest {
        givenSession(signedIn)
        coEvery { playGamesDataSource.showLeaderboard(any(), any()) } returns
            Answer.Success(PlayGamesScreenResult.CLOSED)

        assertEquals(Answer.Success(Unit), repository.showLeaderboard(TestGamesLeaderboard.TOTAL_XP))

        coVerify(exactly = 1) {
            playGamesDataSource.showLeaderboard("id-total_xp", GamesTimeSpan.ALL_TIME)
        }
    }

    @Test
    fun `Given a signed in player When the leaderboard screen signs out Then the session is signed out`() = runTest {
        givenSession(signedIn)
        coEvery { playGamesDataSource.showLeaderboard(any(), any()) } returns
            Answer.Success(PlayGamesScreenResult.SIGNED_OUT)

        assertEquals(Answer.Success(Unit), repository.showLeaderboard(TestGamesLeaderboard.TOTAL_XP))

        coVerify { sessionLocalDataSource.updateSession(GamesSession.SignedOut) }
    }

    @Test
    fun `Given the screen fails When showing a leaderboard Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.ResourceNotFound("no activity"))
        givenSession(signedIn)
        coEvery { playGamesDataSource.showLeaderboard(any(), any()) } returns failure

        assertEquals(failure, repository.showLeaderboard(TestGamesLeaderboard.DAILY_CLASSIC))
    }
}
