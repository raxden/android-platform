package com.raxdenstudios.platform.games.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

internal class GamesPlayerTest {

    @Test
    fun `Given the mock player When it is read Then it has the documented id and display name`() {
        val player = GamesPlayer.mock

        assertEquals(GamesPlayerId("player-1"), player.id)
        assertEquals("Square Player", player.displayName)
    }

    @Test
    fun `Given the mock player When copied with another name Then the id is kept`() {
        val player = GamesPlayer.mock.copy(displayName = "Other")

        assertEquals(GamesPlayer.mock.id, player.id)
        assertEquals("Other", player.displayName)
    }
}
