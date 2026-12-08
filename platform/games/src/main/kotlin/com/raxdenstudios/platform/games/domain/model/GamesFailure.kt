package com.raxdenstudios.platform.games.domain.model

import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Business failures of Play Games, returned as the `Answer.Failure` of the use cases. Which call returns which:
 *
 * - [NotSignedIn]: every call that needs a signed-in player (scores, achievements, ranks, the Play Games screens),
 *   including after `DisableGamesUseCase`. The SDK is not called.
 * - [Unavailable]: `SignInToGamesUseCase` while the session is `GamesSession.Unknown` (no refresh has run yet) or
 *   `GamesSession.Unavailable`, whatever the reason.
 * - `Failure.ResourceNotFound` (from platform-core): the calls that need an attached activity (scores, achievements,
 *   the daily rank that is not cached, the session refresh) fail when none is attached; the screens and the
 *   interactive sign-in need a resumed activity and fail when none is resumed. Retry once an activity is back.
 * - `Failure.Unknown`: the SDK call threw, or a Play Games screen is already open.
 */
sealed interface GamesFailure : Failure {

    /** The operation needs a signed-in player and there is none, so the SDK was not called. */
    data class NotSignedIn(
        override val message: String,
    ) : GamesFailure

    /** Play Games cannot be used yet or at all: the session is not checked or is `GamesSession.Unavailable`. */
    data class Unavailable(
        override val message: String,
    ) : GamesFailure
}
