package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesSession

/**
 * Starts the interactive Play Games sign-in (the player asked for it, for example from Settings) and returns the
 * session after it: [GamesSession.SignedOut] when the player closed it without signing in. A player already signed in
 * is returned as is, without starting the sign-in. [GamesFailure.Unavailable] while the session is not checked yet
 * (`GamesSession.Unknown`, no refresh has run) or Play Games cannot be used; `Failure.ResourceNotFound` when no
 * activity is resumed to start it from, and an unknown failure when the SDK call threw.
 */
interface SignInToGamesUseCase : SuspendUseCase<SignInToGamesUseCase.Params, GamesSession> {

    data object Params
}

internal class SignInToGamesUseCaseImpl(
    private val gamesRepository: GamesRepository,
) : SignInToGamesUseCase {

    override suspend fun invoke(
        params: SignInToGamesUseCase.Params,
    ): Answer<GamesSession, Failure> = gamesRepository.signIn()
}
