package com.raxdenstudios.platform.games.di

import com.raxdenstudios.platform.core.di.DILibrary
import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.games.di.module.GamesDataDIModule
import com.raxdenstudios.platform.games.di.module.GamesDomainDIModule
import com.raxdenstudios.platform.games.domain.model.GamesAchievementKey
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboard

/**
 * DI entry point of Google Play Games Services v2: the session, sign-in, the Play Games screens, achievements and
 * leaderboards, and the [com.raxdenstudios.platform.games.activity.GamesActivityBinder] the app attaches its
 * activities to. It needs the `DispatcherProvider` bound by platform-core's `CoreDILibrary`.
 *
 * The app keeps the Play Games app id (the `com.google.android.gms.games.APP_ID` meta-data) in its own manifest,
 * because each app has its own id.
 *
 * ## Setup
 *
 * Load it next to `CoreDILibrary`, with the leaderboards and achievements the app declares:
 *
 * ```kotlin
 * enum class AppLeaderboard(
 *     override val key: String,
 *     @StringRes override val idRes: Int,
 *     override val timeSpan: GamesTimeSpan,
 * ) : GamesLeaderboard {
 *     TOTAL_XP(key = "total_xp", idRes = R.string.games_leaderboard_total_xp, timeSpan = GamesTimeSpan.ALL_TIME),
 * }
 *
 * val gamesLibrary = GamesDILibrary(
 *     leaderboards = AppLeaderboard.entries,
 *     achievements = mapOf(GamesAchievementKey("solved_10") to R.string.games_achievement_solved_10),
 * )
 * // Pass CoreDILibrary() and gamesLibrary to the DI setup of the app.
 * ```
 *
 * ## Usage
 *
 * Refresh the session when the app comes to the foreground, or disable Play Games while the app's kill switch is off:
 *
 * ```kotlin
 * if (isPlayGamesEnabled) {
 *     refreshGamesSessionUseCase(RefreshGamesSessionUseCase.Params)
 * } else {
 *     disableGamesUseCase(DisableGamesUseCase.Params)
 * }
 * submitGamesScoreUseCase(SubmitGamesScoreUseCase.Params(AppLeaderboard.TOTAL_XP, score = 1_200L))
 * ```
 *
 * @param leaderboards Every leaderboard the app declares. Only the keys are checked for uniqueness, but the use cases
 * accept any [GamesLeaderboard], so the app must pass the same entries it registered here, and keys must be unique
 * across all of them because the rank cache is keyed by `key`.
 * @param achievements The string resource with the Play Games id of each achievement, by key. A key sent to Play
 * Games without an entry here is logged as an error and skipped.
 * @throws IllegalArgumentException if a leaderboard key is repeated.
 */
class GamesDILibrary(
    leaderboards: List<GamesLeaderboard>,
    private val achievements: Map<GamesAchievementKey, Int>,
) : DILibrary {

    init {
        val repeatedKeys = leaderboards.groupingBy { leaderboard -> leaderboard.key }
            .eachCount()
            .filterValues { count -> count > 1 }
            .keys
        require(repeatedKeys.isEmpty()) { "leaderboards keys must be unique, repeated: $repeatedKeys" }
    }

    override fun initialize() = Unit

    override fun getModules(): List<DIModule> = listOf(
        GamesDataDIModule(achievements = achievements),
        GamesDomainDIModule(),
    )
}
