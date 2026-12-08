package com.raxdenstudios.platform.games.data.provider

import android.content.Context
import com.raxdenstudios.platform.games.domain.model.GamesAchievementKey

/**
 * The Play Games id (`CgkI…`) of each achievement, read from the string resources the app passed to `GamesDILibrary`.
 * It reads resources, so it is a provider of the data layer, not a mapper.
 */
internal interface GamesAchievementIdProvider {

    /**
     * The Play Games id of every achievement the app mapped. A key missing here has no achievement (the app did not
     * map it).
     */
    fun getAchievementIds(): Map<GamesAchievementKey, String>
}

internal class GamesAchievementIdProviderImpl(
    context: Context,
    private val achievements: Map<GamesAchievementKey, Int>,
) : GamesAchievementIdProvider {

    private val resources = context.applicationContext.resources

    override fun getAchievementIds(): Map<GamesAchievementKey, String> =
        achievements.mapValues { (_, resId) -> resources.getString(resId) }
}
