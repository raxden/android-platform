package com.raxdenstudios.platform.games.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

internal class GamesLeaderboardTest {

    @Test
    fun `Given the best rank When the top percent is read Then it is 1`() {
        assertEquals(1, GamesLeaderboardRank(rank = 1, scoreCount = 200).topPercent)
    }

    @Test
    fun `Given the last rank When the top percent is read Then it is 100`() {
        assertEquals(100, GamesLeaderboardRank(rank = 200, scoreCount = 200).topPercent)
    }

    @Test
    fun `Given a rank that is not a whole percentage When the top percent is read Then it is rounded up`() {
        assertEquals(34, GamesLeaderboardRank(rank = 101, scoreCount = 300).topPercent)
        assertEquals(1, GamesLeaderboardRank(rank = 1, scoreCount = 1_000).topPercent)
        assertEquals(51, GamesLeaderboardRank(rank = 101, scoreCount = 200).topPercent)
    }

    @Test
    fun `Given fewer scores than the rank When the top percent is read Then it is clamped to 100`() {
        assertEquals(100, GamesLeaderboardRank(rank = 500, scoreCount = 200).topPercent)
    }
}
