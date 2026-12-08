package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesAchievementsRepository
import com.raxdenstudios.platform.games.domain.model.GamesAchievementKey
import com.raxdenstudios.platform.games.domain.model.GamesAchievementsSync
import com.raxdenstudios.platform.games.domain.model.GamesFailure

/**
 * Unlocks in Play Games the achievements just unlocked on the device, without reading them first. The ones whose SDK
 * call fails are reported in [GamesAchievementsSync.failed] and left to the next
 * [ReconcileGamesAchievementsUseCase]; a key the app did not map to an id is logged and in neither set.
 * [GamesFailure.NotSignedIn] without a signed-in player (also once the app disabled Play Games with
 * [DisableGamesUseCase]); [Failure.ResourceNotFound] when no activity is attached (see
 * [ObserveGamesActivityAttachedUseCase]), to be sent again once one is. Unlocking an unlocked achievement is a no-op.
 */
interface UnlockGamesAchievementsUseCase :
    SuspendUseCase<UnlockGamesAchievementsUseCase.Params, GamesAchievementsSync> {

    /** @property keys The achievements just unlocked on the device. */
    data class Params(
        val keys: Set<GamesAchievementKey>,
    )
}

internal class UnlockGamesAchievementsUseCaseImpl(
    private val gamesAchievementsRepository: GamesAchievementsRepository,
) : UnlockGamesAchievementsUseCase {

    override suspend fun invoke(
        params: UnlockGamesAchievementsUseCase.Params,
    ): Answer<GamesAchievementsSync, Failure> = gamesAchievementsRepository.unlock(params.keys)
}
