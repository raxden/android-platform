package com.raxdenstudios.platform.games.di.module

import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.games.activity.GamesActivityBinder
import com.raxdenstudios.platform.games.data.datasource.local.GamesLeaderboardRankLocalDataSource
import com.raxdenstudios.platform.games.data.datasource.local.GamesLeaderboardRankLocalDataSourceImpl
import com.raxdenstudios.platform.games.data.datasource.local.GamesSessionLocalDataSource
import com.raxdenstudios.platform.games.data.datasource.local.GamesSessionLocalDataSourceImpl
import com.raxdenstudios.platform.games.data.datasource.remote.PlayGamesDataSource
import com.raxdenstudios.platform.games.data.datasource.remote.PlayGamesDataSourceImpl
import com.raxdenstudios.platform.games.data.provider.GamesAchievementIdProvider
import com.raxdenstudios.platform.games.data.provider.GamesAchievementIdProviderImpl
import com.raxdenstudios.platform.games.data.provider.GamesLeaderboardIdProvider
import com.raxdenstudios.platform.games.data.provider.GamesLeaderboardIdProviderImpl
import com.raxdenstudios.platform.games.data.repository.GamesAchievementsRepository
import com.raxdenstudios.platform.games.data.repository.GamesAchievementsRepositoryImpl
import com.raxdenstudios.platform.games.data.repository.GamesLeaderboardsRepository
import com.raxdenstudios.platform.games.data.repository.GamesLeaderboardsRepositoryImpl
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.data.repository.GamesRepositoryImpl
import com.raxdenstudios.platform.games.domain.model.GamesAchievementKey
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module
import java.time.Clock

/**
 * Singles: the session store is the process-wide session, the rank store the ranks read in this process, and the Play
 * Games data source holds the attached activity, which the binder (attached by the app) and the repositories must
 * share. `DispatcherProvider` comes from platform-core's `CoreDILibrary`. `Clock` is not bound in Koin, so the library
 * never clashes with an app binding of it.
 */
internal class GamesDataDIModule(
    private val achievements: Map<GamesAchievementKey, Int>,
) : DIModule {

    override fun get(): Module = module {
        singleOf(::GamesSessionLocalDataSourceImpl) bind GamesSessionLocalDataSource::class
        singleOf(::GamesLeaderboardRankLocalDataSourceImpl) bind GamesLeaderboardRankLocalDataSource::class
        single { PlayGamesDataSourceImpl(context = androidContext(), dispatcherProvider = get()) }
        single<PlayGamesDataSource> { get<PlayGamesDataSourceImpl>() }
        single<GamesActivityBinder> { get<PlayGamesDataSourceImpl>() }
        factoryOf(::GamesRepositoryImpl) bind GamesRepository::class
        factory<GamesAchievementIdProvider> {
            GamesAchievementIdProviderImpl(context = androidContext(), achievements = achievements)
        }
        factoryOf(::GamesAchievementsRepositoryImpl) bind GamesAchievementsRepository::class
        factory<GamesLeaderboardIdProvider> { GamesLeaderboardIdProviderImpl(context = androidContext()) }
        factory<GamesLeaderboardsRepository> {
            GamesLeaderboardsRepositoryImpl(
                sessionLocalDataSource = get(),
                rankLocalDataSource = get(),
                playGamesDataSource = get(),
                leaderboardIdProvider = get(),
                clock = Clock.systemUTC(),
            )
        }
    }
}
