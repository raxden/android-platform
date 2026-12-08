package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesSession

/**
 * Brings the Play Games session up to date, run every time the app comes to the foreground: checks that Play Games
 * can be used and reads whether the automatic sign-in of Play Games (run by the SDK itself when the first activity is
 * created) signed the player in. An app with a kill switch calls [DisableGamesUseCase] instead while it is off. The
 * automatic sign-in is not retried by Play Games when it fails, so the player signs in with [SignInToGamesUseCase].
 *
 * Returns the stored session: [GamesSession.Unavailable] when Play Games cannot be used (no Google Play services, or
 * the SDK failed to start), [GamesSession.SignedOut] when the check fails, [GamesSession.SignedIn] otherwise. It fails
 * with `Failure.ResourceNotFound` when no activity is attached, and with an unknown failure when the signed-in player
 * cannot be read; both leave the stored session as it was.
 */
interface RefreshGamesSessionUseCase : SuspendUseCase<RefreshGamesSessionUseCase.Params, GamesSession> {

    data object Params
}

internal class RefreshGamesSessionUseCaseImpl(
    private val gamesRepository: GamesRepository,
) : RefreshGamesSessionUseCase {

    override suspend fun invoke(
        params: RefreshGamesSessionUseCase.Params,
    ): Answer<GamesSession, Failure> = gamesRepository.refreshSession()
}
