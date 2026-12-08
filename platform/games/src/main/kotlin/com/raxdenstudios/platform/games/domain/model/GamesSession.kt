package com.raxdenstudios.platform.games.domain.model

/**
 * Whether the player is signed in to Play Games in this process. Signing in is optional: whatever the session, the
 * game keeps all its progress on the device.
 */
sealed interface GamesSession {

    /** Not checked yet: no refresh has run since the process started. */
    data object Unknown : GamesSession

    /** Play Games cannot be used in this process; the reason says why. */
    data class Unavailable(
        val reason: Reason,
    ) : GamesSession {

        enum class Reason {
            /** Turned off by the app (its kill switch) with `DisableGamesUseCase`. */
            DISABLED,

            /** Google Play services is missing, disabled or too old on the device. */
            NO_PLAY_SERVICES,

            /** The Play Games SDK could not be initialised. */
            ERROR,
        }
    }

    /** Play Games is available but the player is not signed in; signing in from Settings is possible. */
    data object SignedOut : GamesSession

    /** Play Games is available and the player is signed in; [player] is the signed-in player. */
    data class SignedIn(
        val player: GamesPlayer,
    ) : GamesSession
}
