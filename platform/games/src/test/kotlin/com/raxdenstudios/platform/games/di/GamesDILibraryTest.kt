package com.raxdenstudios.platform.games.di

import android.content.Context
import com.raxdenstudios.platform.core.di.CoreDILibrary
import com.raxdenstudios.platform.games.activity.GamesActivityBinder
import com.raxdenstudios.platform.games.domain.DisableGamesUseCase
import com.raxdenstudios.platform.games.domain.GetGamesLeaderboardRankUseCase
import com.raxdenstudios.platform.games.domain.ObserveGamesActivityAttachedUseCase
import com.raxdenstudios.platform.games.domain.ObserveGamesSessionUseCase
import com.raxdenstudios.platform.games.domain.ReconcileGamesAchievementsUseCase
import com.raxdenstudios.platform.games.domain.RefreshGamesSessionUseCase
import com.raxdenstudios.platform.games.domain.ShowGamesAchievementsUseCase
import com.raxdenstudios.platform.games.domain.ShowGamesLeaderboardUseCase
import com.raxdenstudios.platform.games.domain.ShowGamesLeaderboardsUseCase
import com.raxdenstudios.platform.games.domain.SignInToGamesUseCase
import com.raxdenstudios.platform.games.domain.SubmitGamesScoreUseCase
import com.raxdenstudios.platform.games.domain.UnlockGamesAchievementsUseCase
import com.raxdenstudios.platform.games.domain.model.GamesAchievementKey
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboard
import com.raxdenstudios.platform.games.domain.model.GamesTimeSpan
import com.raxdenstudios.platform.games.domain.model.TestGamesLeaderboard
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.dsl.koinApplication

internal class GamesDILibraryTest {

    private val achievements = mapOf(GamesAchievementKey("solved_10") to 1)
    private var koin: Koin? = null

    @After
    fun tearDown() {
        koin?.close()
    }

    @Test
    fun `Given unique leaderboard keys When constructed Then builds the data and domain modules`() {
        val library = GamesDILibrary(leaderboards = TestGamesLeaderboard.entries, achievements = achievements)

        assertEquals(2, library.getModules().size)
    }

    @Test
    fun `Given no leaderboards When constructed Then builds the modules`() {
        val library = GamesDILibrary(leaderboards = emptyList(), achievements = emptyMap())

        assertEquals(2, library.getModules().size)
    }

    @Test
    fun `Given a repeated leaderboard key When constructed Then throws IllegalArgumentException`() {
        val repeated = object : GamesLeaderboard {
            override val key = TestGamesLeaderboard.DAILY_CLASSIC.key
            override val idRes = 1
            override val timeSpan = GamesTimeSpan.ALL_TIME
        }
        try {
            GamesDILibrary(
                leaderboards = listOf(TestGamesLeaderboard.DAILY_CLASSIC, repeated),
                achievements = achievements,
            )
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("leaderboards keys must be unique"))
            assertTrue(e.message.orEmpty().contains(TestGamesLeaderboard.DAILY_CLASSIC.key))
        }
    }

    @Test
    fun `Given the library When initialized Then it does nothing`() {
        GamesDILibrary(leaderboards = TestGamesLeaderboard.entries, achievements = achievements).initialize()
    }

    @Test
    fun `Given the core and games libraries When resolving every public use case Then each one is provided`() {
        val koin = startKoin()

        assertNotNull(koin.get<ObserveGamesSessionUseCase>())
        assertNotNull(koin.get<RefreshGamesSessionUseCase>())
        assertNotNull(koin.get<DisableGamesUseCase>())
        assertNotNull(koin.get<SignInToGamesUseCase>())
        assertNotNull(koin.get<ShowGamesAchievementsUseCase>())
        assertNotNull(koin.get<ShowGamesLeaderboardsUseCase>())
        assertNotNull(koin.get<ShowGamesLeaderboardUseCase>())
        assertNotNull(koin.get<ReconcileGamesAchievementsUseCase>())
        assertNotNull(koin.get<UnlockGamesAchievementsUseCase>())
        assertNotNull(koin.get<ObserveGamesActivityAttachedUseCase>())
        assertNotNull(koin.get<SubmitGamesScoreUseCase>())
        assertNotNull(koin.get<GetGamesLeaderboardRankUseCase>())
    }

    @Test
    fun `Given the core and games libraries When resolving the activity binder Then it is a single instance`() {
        val koin = startKoin()

        assertSame(koin.get<GamesActivityBinder>(), koin.get<GamesActivityBinder>())
    }

    private fun startKoin(): Koin {
        val games = GamesDILibrary(leaderboards = TestGamesLeaderboard.entries, achievements = achievements)
        return koinApplication {
            androidContext(mockk<Context>(relaxed = true))
            modules((CoreDILibrary().getModules() + games.getModules()).map { module -> module.get() })
        }.koin.also { koin = it }
    }
}
