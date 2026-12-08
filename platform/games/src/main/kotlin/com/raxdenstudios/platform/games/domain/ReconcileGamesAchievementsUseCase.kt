package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesAchievementsRepository
import com.raxdenstudios.platform.games.domain.model.GamesAchievementKey
import com.raxdenstudios.platform.games.domain.model.GamesAchievementsSync
import com.raxdenstudios.platform.games.domain.model.GamesFailure

/**
 * Brings Play Games up to date with the achievements unlocked on the device: reads the player's achievements from the
 * server and unlocks only the ones of [Params.unlocked] still locked there. Meant to run once each time the player
 * becomes signed in, a rule the caller enforces (this use case keeps no state). Idempotent: run again, it sends nothing
 * new. [GamesFailure.NotSignedIn] without a signed-in player (also once the app disabled Play Games with
 * [DisableGamesUseCase]), [Failure.ResourceNotFound] without an attached activity (see
 * [ObserveGamesActivityAttachedUseCase]), which can also stop the unlocks midway (the ones already sent stay unlocked).
 * Any other failure means Play Games could not be read and nothing was sent; an achievement whose unlock fails is
 * listed in [GamesAchievementsSync.failed].
 */
interface ReconcileGamesAchievementsUseCase :
    SuspendUseCase<ReconcileGamesAchievementsUseCase.Params, GamesAchievementsSync> {

    /** @property unlocked Every achievement unlocked on the device. */
    data class Params(
        val unlocked: Set<GamesAchievementKey>,
    )
}

internal class ReconcileGamesAchievementsUseCaseImpl(
    private val gamesAchievementsRepository: GamesAchievementsRepository,
) : ReconcileGamesAchievementsUseCase {

    override suspend fun invoke(
        params: ReconcileGamesAchievementsUseCase.Params,
    ): Answer<GamesAchievementsSync, Failure> = gamesAchievementsRepository.reconcile(params.unlocked)
}
