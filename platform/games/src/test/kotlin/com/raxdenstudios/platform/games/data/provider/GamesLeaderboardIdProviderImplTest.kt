package com.raxdenstudios.platform.games.data.provider

import android.content.Context
import android.content.res.Resources
import com.raxdenstudios.platform.games.domain.model.TestGamesLeaderboard
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class GamesLeaderboardIdProviderImplTest {

    private val resources: Resources = mockk()
    private val appContext: Context = mockk {
        every { resources } returns this@GamesLeaderboardIdProviderImplTest.resources
    }
    private val context: Context = mockk {
        every { applicationContext } returns appContext
    }

    private lateinit var provider: GamesLeaderboardIdProviderImpl

    @Before
    fun setUp() {
        every { resources.getString(any()) } answers { "id-${firstArg<Int>()}" }
        provider = GamesLeaderboardIdProviderImpl(context)
    }

    @Test
    fun `Given a leaderboard When its id is read Then its string resource is resolved`() {
        assertEquals("id-1001", provider.getLeaderboardId(TestGamesLeaderboard.DAILY_CLASSIC))
    }

    @Test
    fun `Given every leaderboard When their ids are read Then each resolves its own resource`() {
        assertEquals(
            mapOf(
                TestGamesLeaderboard.DAILY_CLASSIC to "id-1001",
                TestGamesLeaderboard.DAILY_LINKS to "id-1002",
                TestGamesLeaderboard.TOTAL_XP to "id-1003",
            ),
            TestGamesLeaderboard.entries.associateWith { leaderboard -> provider.getLeaderboardId(leaderboard) },
        )
    }
}
