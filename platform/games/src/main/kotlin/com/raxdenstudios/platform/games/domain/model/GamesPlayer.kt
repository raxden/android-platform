package com.raxdenstudios.platform.games.domain.model

/** Play Games id of a player; stable for the player across the games of the developer. */
@JvmInline
value class GamesPlayerId(
    val value: String,
)

/**
 * The player signed in to Play Games.
 *
 * @property id The Play Games player id.
 * @property displayName The name the player chose in Play Games (a gamer tag, not the Google account name). Never
 * tracked in analytics.
 */
data class GamesPlayer(
    val id: GamesPlayerId,
    val displayName: String,
) {
    companion object {

        /**
         * A ready-made player for unit tests in apps. It is public on purpose, so an app need not build its own.
         */
        val mock = GamesPlayer(
            id = GamesPlayerId("player-1"),
            displayName = "Square Player",
        )
    }
}
