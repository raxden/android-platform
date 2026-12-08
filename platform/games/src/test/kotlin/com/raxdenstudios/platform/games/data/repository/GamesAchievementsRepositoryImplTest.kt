package com.raxdenstudios.platform.games.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.datasource.local.GamesSessionLocalDataSource
import com.raxdenstudios.platform.games.data.datasource.remote.PlayGamesDataSource
import com.raxdenstudios.platform.games.data.provider.GamesAchievementIdProvider
import com.raxdenstudios.platform.games.domain.model.GamesAchievementKey
import com.raxdenstudios.platform.games.domain.model.GamesAchievementsSync
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesPlayer
import com.raxdenstudios.platform.games.domain.model.GamesSession
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

internal class GamesAchievementsRepositoryImplTest {

    private val sessionLocalDataSource: GamesSessionLocalDataSource = mockk()
    private val playGamesDataSource: PlayGamesDataSource = mockk()
    private val achievementIdProvider: GamesAchievementIdProvider = mockk()

    private val solved10 = GamesAchievementKey("solved_10")
    private val solved100 = GamesAchievementKey("solved_100")
    private val streak7 = GamesAchievementKey("streak_7")

    private val knownIds = setOf("id-solved-10", "id-solved-100", "id-streak-7")

    private lateinit var repository: GamesAchievementsRepositoryImpl

    @Before
    fun setUp() {
        every { achievementIdProvider.getAchievementIds() } returns mapOf(
            solved10 to "id-solved-10",
            solved100 to "id-solved-100",
            streak7 to "id-streak-7",
        )
        coEvery { playGamesDataSource.unlockAchievement(any()) } returns Answer.Success(Unit)
        givenSession(GamesSession.SignedIn(GamesPlayer.mock))
        repository = GamesAchievementsRepositoryImpl(sessionLocalDataSource, playGamesDataSource, achievementIdProvider)
    }

    private fun givenSession(
        session: GamesSession,
    ) {
        coEvery { sessionLocalDataSource.getSession() } returns Answer.Success(session)
    }

    private fun givenUnlockedInPlayGames(
        vararg ids: String,
    ) {
        coEvery { playGamesDataSource.loadUnlockedAchievementIds() } returns Answer.Success(ids.toSet())
    }

    @Test
    fun `Given a session that is not signed in When reconciled Then NotSignedIn is returned, SDK untouched`() =
        runTest {
            listOf(
                GamesSession.Unknown,
                GamesSession.SignedOut,
                GamesSession.Unavailable(GamesSession.Unavailable.Reason.DISABLED),
            ).forEach { session ->
                givenSession(session)

                val result = repository.reconcile(setOf(solved10))

                assertTrue((result as Answer.Failure).value is GamesFailure.NotSignedIn)
            }
            coVerify(exactly = 0) { playGamesDataSource.loadUnlockedAchievementIds() }
            coVerify(exactly = 0) { playGamesDataSource.unlockAchievement(any()) }
        }

    @Test
    fun `Given a session that is not signed in When unlocked Then NotSignedIn, SDK untouched`() = runTest {
        listOf(
            GamesSession.Unknown,
            GamesSession.SignedOut,
            GamesSession.Unavailable(GamesSession.Unavailable.Reason.NO_PLAY_SERVICES),
        ).forEach { session ->
            givenSession(session)

            val result = repository.unlock(setOf(solved10))

            assertTrue((result as Answer.Failure).value is GamesFailure.NotSignedIn)
        }
        coVerify(exactly = 0) { playGamesDataSource.unlockAchievement(any()) }
    }

    @Test
    fun `Given the session cannot be read When reconciled Then NotSignedIn is returned`() = runTest {
        coEvery { sessionLocalDataSource.getSession() } returns Answer.Failure(Failure.Unknown("db"))

        val result = repository.reconcile(setOf(solved10))

        assertTrue((result as Answer.Failure).value is GamesFailure.NotSignedIn)
        coVerify(exactly = 0) { playGamesDataSource.loadUnlockedAchievementIds() }
    }

    @Test
    fun `Given some achievements already unlocked When reconciled Then only the missing ones are unlocked`() = runTest {
        givenUnlockedInPlayGames("id-solved-10")

        val result = repository.reconcile(setOf(solved10, solved100, streak7))

        assertEquals(
            Answer.Success(GamesAchievementsSync(unlocked = setOf(solved100, streak7), failed = emptySet())),
            result,
        )
        coVerify(exactly = 0) { playGamesDataSource.unlockAchievement("id-solved-10") }
        coVerify(exactly = 1) { playGamesDataSource.unlockAchievement("id-solved-100") }
        coVerify(exactly = 1) { playGamesDataSource.unlockAchievement("id-streak-7") }
    }

    @Test
    fun `Given every achievement already unlocked When reconciled Then nothing is sent`() = runTest {
        givenUnlockedInPlayGames("id-solved-10", "id-solved-100")

        val result = repository.reconcile(setOf(solved10, solved100))

        assertEquals(Answer.Success(GamesAchievementsSync.empty), result)
        coVerify(exactly = 0) { playGamesDataSource.unlockAchievement(any()) }
    }

    @Test
    fun `Given the achievements cannot be loaded When reconciled Then the failure is returned and nothing is sent`() =
        runTest {
            val failure = Answer.Failure(Failure.ResourceNotFound("no activity"))
            coEvery { playGamesDataSource.loadUnlockedAchievementIds() } returns failure

            val result = repository.reconcile(setOf(solved10))

            assertEquals(failure, result)
            coVerify(exactly = 0) { playGamesDataSource.unlockAchievement(any()) }
        }

    @Test
    fun `Given an unlock fails When reconciled Then it goes to failed and the others are unlocked`() = runTest {
        givenUnlockedInPlayGames()
        coEvery { playGamesDataSource.unlockAchievement("id-solved-100") } returns
            Answer.Failure(Failure.Unknown("net"))

        val result = repository.reconcile(setOf(solved10, solved100))

        assertEquals(
            Answer.Success(GamesAchievementsSync(unlocked = setOf(solved10), failed = setOf(solved100))),
            result,
        )
    }

    @Test
    fun `Given a key with no Play Games id When reconciled Then it is skipped without calling the SDK`() = runTest {
        val unmapped = GamesAchievementKey("unmapped")
        givenUnlockedInPlayGames()

        val result = repository.reconcile(setOf(unmapped, solved10))

        assertEquals(
            Answer.Success(GamesAchievementsSync(unlocked = setOf(solved10), failed = emptySet())),
            result,
        )
        coVerify(exactly = 1) { playGamesDataSource.unlockAchievement(any()) }
    }

    @Test
    fun `Given the activity is lost midway When reconciled Then the call fails and no more keys are sent`() = runTest {
        givenUnlockedInPlayGames()
        val failure = Answer.Failure(Failure.ResourceNotFound("no activity"))
        coEvery { playGamesDataSource.unlockAchievement("id-solved-100") } returns failure

        val result = repository.reconcile(setOf(solved10, solved100, streak7))

        assertEquals(failure, result)
        coVerify(exactly = 1) { playGamesDataSource.unlockAchievement("id-solved-10") }
        coVerify(exactly = 1) { playGamesDataSource.unlockAchievement("id-solved-100") }
        coVerify(exactly = 0) { playGamesDataSource.unlockAchievement("id-streak-7") }
    }

    @Test
    fun `Given a signed in player When unlocked Then every key is sent without loading the achievements`() = runTest {
        val result = repository.unlock(setOf(solved10, solved100))

        assertEquals(
            Answer.Success(GamesAchievementsSync(unlocked = setOf(solved10, solved100), failed = emptySet())),
            result,
        )
        coVerify(exactly = 1) { playGamesDataSource.unlockAchievement("id-solved-10") }
        coVerify(exactly = 1) { playGamesDataSource.unlockAchievement("id-solved-100") }
        coVerify(exactly = 0) { playGamesDataSource.loadUnlockedAchievementIds() }
    }

    @Test
    fun `Given an unlock failure and an unmapped key When unlocked Then the key is skipped and the other fails`() =
        runTest {
            val unmapped = GamesAchievementKey("unmapped")
            coEvery { playGamesDataSource.unlockAchievement("id-solved-10") } returns
                Answer.Failure(Failure.Unknown("net"))

            val result = repository.unlock(setOf(solved10, unmapped, solved100))

            assertEquals(
                Answer.Success(GamesAchievementsSync(unlocked = setOf(solved100), failed = setOf(solved10))),
                result,
            )
            coVerify(exactly = 0) { playGamesDataSource.unlockAchievement(match { it !in knownIds }) }
        }

    @Test
    fun `Given the activity is lost midway When unlocked Then the call fails and no more keys are sent`() = runTest {
        val failure = Answer.Failure(Failure.ResourceNotFound("no activity"))
        coEvery { playGamesDataSource.unlockAchievement("id-solved-100") } returns failure

        val result = repository.unlock(setOf(solved10, solved100, streak7))

        assertEquals(failure, result)
        coVerify(exactly = 1) { playGamesDataSource.unlockAchievement("id-solved-10") }
        coVerify(exactly = 1) { playGamesDataSource.unlockAchievement("id-solved-100") }
        coVerify(exactly = 0) { playGamesDataSource.unlockAchievement("id-streak-7") }
    }

    @Test
    fun `Given a failure other than ResourceNotFound When unlocked Then it goes to failed and the loop continues`() =
        runTest {
            coEvery { playGamesDataSource.unlockAchievement("id-solved-100") } returns
                Answer.Failure(Failure.Unknown("net"))

            val result = repository.unlock(setOf(solved10, solved100, streak7))

            assertEquals(
                Answer.Success(
                    GamesAchievementsSync(unlocked = setOf(solved10, streak7), failed = setOf(solved100)),
                ),
                result,
            )
        }
}
