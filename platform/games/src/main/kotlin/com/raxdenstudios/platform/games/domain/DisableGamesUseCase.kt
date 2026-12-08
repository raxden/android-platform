package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesSession

/**
 * Turns Play Games off for this process: stores the session as [GamesSession.Unavailable] with
 * [GamesSession.Unavailable.Reason.DISABLED] and returns it. The app calls it instead of [RefreshGamesSessionUseCase]
 * while its kill switch is off; every later call that needs a signed-in player fails without calling the SDK. It does
 * not stop the SDK, which starts itself and runs its automatic sign-in at process start.
 */
interface DisableGamesUseCase : SuspendUseCase<DisableGamesUseCase.Params, GamesSession> {

    data object Params
}

internal class DisableGamesUseCaseImpl(
    private val gamesRepository: GamesRepository,
) : DisableGamesUseCase {

    override suspend fun invoke(
        params: DisableGamesUseCase.Params,
    ): Answer<GamesSession, Failure> = gamesRepository.disable()
}
