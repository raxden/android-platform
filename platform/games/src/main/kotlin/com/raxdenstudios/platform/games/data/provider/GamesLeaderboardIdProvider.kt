package com.raxdenstudios.platform.games.data.provider

import android.content.Context
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboard

/**
 * The Play Games id (`CgkI…`) of each leaderboard, read from its [GamesLeaderboard.idRes] string resource. It reads
 * resources, so it is a provider of the data layer, not a mapper.
 */
internal interface GamesLeaderboardIdProvider {

    /** The Play Games id of [leaderboard], the one the SDK calls take. */
    fun getLeaderboardId(
        leaderboard: GamesLeaderboard,
    ): String
}

internal class GamesLeaderboardIdProviderImpl(
    context: Context,
) : GamesLeaderboardIdProvider {

    private val resources = context.applicationContext.resources

    override fun getLeaderboardId(
        leaderboard: GamesLeaderboard,
    ): String = resources.getString(leaderboard.idRes)
}
