package com.raxdenstudios.platform.games.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal class GamesAchievementsSyncTest {

    @Test
    fun `Given the empty sync When unlocked and failed are read Then both are empty`() {
        val sync = GamesAchievementsSync.empty

        assertTrue(sync.unlocked.isEmpty())
        assertTrue(sync.failed.isEmpty())
    }

    @Test
    fun `Given the empty sync When copied with an unlocked key Then only unlocked changes`() {
        val key = GamesAchievementKey("solved_10")

        val sync = GamesAchievementsSync.empty.copy(unlocked = setOf(key))

        assertEquals(setOf(key), sync.unlocked)
        assertTrue(sync.failed.isEmpty())
    }
}
