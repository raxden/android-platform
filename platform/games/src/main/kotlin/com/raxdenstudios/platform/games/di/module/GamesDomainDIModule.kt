package com.raxdenstudios.platform.games.di.module

import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.games.domain.DisableGamesUseCase
import com.raxdenstudios.platform.games.domain.DisableGamesUseCaseImpl
import com.raxdenstudios.platform.games.domain.GetGamesLeaderboardRankUseCase
import com.raxdenstudios.platform.games.domain.GetGamesLeaderboardRankUseCaseImpl
import com.raxdenstudios.platform.games.domain.ObserveGamesActivityAttachedUseCase
import com.raxdenstudios.platform.games.domain.ObserveGamesActivityAttachedUseCaseImpl
import com.raxdenstudios.platform.games.domain.ObserveGamesSessionUseCase
import com.raxdenstudios.platform.games.domain.ObserveGamesSessionUseCaseImpl
import com.raxdenstudios.platform.games.domain.ReconcileGamesAchievementsUseCase
import com.raxdenstudios.platform.games.domain.ReconcileGamesAchievementsUseCaseImpl
import com.raxdenstudios.platform.games.domain.RefreshGamesSessionUseCase
import com.raxdenstudios.platform.games.domain.RefreshGamesSessionUseCaseImpl
import com.raxdenstudios.platform.games.domain.ShowGamesAchievementsUseCase
import com.raxdenstudios.platform.games.domain.ShowGamesAchievementsUseCaseImpl
import com.raxdenstudios.platform.games.domain.ShowGamesLeaderboardUseCase
import com.raxdenstudios.platform.games.domain.ShowGamesLeaderboardUseCaseImpl
import com.raxdenstudios.platform.games.domain.ShowGamesLeaderboardsUseCase
import com.raxdenstudios.platform.games.domain.ShowGamesLeaderboardsUseCaseImpl
import com.raxdenstudios.platform.games.domain.SignInToGamesUseCase
import com.raxdenstudios.platform.games.domain.SignInToGamesUseCaseImpl
import com.raxdenstudios.platform.games.domain.SubmitGamesScoreUseCase
import com.raxdenstudios.platform.games.domain.SubmitGamesScoreUseCaseImpl
import com.raxdenstudios.platform.games.domain.UnlockGamesAchievementsUseCase
import com.raxdenstudios.platform.games.domain.UnlockGamesAchievementsUseCaseImpl
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * Binds every Play Games use case to its `*Impl` as a factory: each injection gets a new use case, and none keeps state
 * of its own. The state lives in the singles of [GamesDataDIModule] (the session and the rank cache) and in the
 * attached activity.
 */
internal class GamesDomainDIModule : DIModule {

    override fun get(): Module = module {
        factoryOf(::ObserveGamesSessionUseCaseImpl) bind ObserveGamesSessionUseCase::class
        factoryOf(::RefreshGamesSessionUseCaseImpl) bind RefreshGamesSessionUseCase::class
        factoryOf(::DisableGamesUseCaseImpl) bind DisableGamesUseCase::class
        factoryOf(::SignInToGamesUseCaseImpl) bind SignInToGamesUseCase::class
        factoryOf(::ShowGamesAchievementsUseCaseImpl) bind ShowGamesAchievementsUseCase::class
        factoryOf(::ShowGamesLeaderboardsUseCaseImpl) bind ShowGamesLeaderboardsUseCase::class
        factoryOf(::ReconcileGamesAchievementsUseCaseImpl) bind ReconcileGamesAchievementsUseCase::class
        factoryOf(::UnlockGamesAchievementsUseCaseImpl) bind UnlockGamesAchievementsUseCase::class
        factoryOf(::ObserveGamesActivityAttachedUseCaseImpl) bind ObserveGamesActivityAttachedUseCase::class
        factoryOf(::ShowGamesLeaderboardUseCaseImpl) bind ShowGamesLeaderboardUseCase::class
        factoryOf(::SubmitGamesScoreUseCaseImpl) bind SubmitGamesScoreUseCase::class
        factoryOf(::GetGamesLeaderboardRankUseCaseImpl) bind GetGamesLeaderboardRankUseCase::class
    }
}
