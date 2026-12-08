package com.raxdenstudios.platform.games.domain.model

internal enum class TestGamesLeaderboard(
    override val key: String,
    override val idRes: Int,
    override val timeSpan: GamesTimeSpan,
) : GamesLeaderboard {

    DAILY_CLASSIC(
        key = "daily_classic",
        idRes = 1001,
        timeSpan = GamesTimeSpan.DAILY,
    ),
    DAILY_LINKS(
        key = "daily_links",
        idRes = 1002,
        timeSpan = GamesTimeSpan.DAILY,
    ),
    TOTAL_XP(
        key = "total_xp",
        idRes = 1003,
        timeSpan = GamesTimeSpan.ALL_TIME,
    ),
}
