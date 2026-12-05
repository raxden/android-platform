package com.raxdenstudios.platform.featureflag.domain.model

internal enum class TestLongParam(
    override val key: String,
    override val defaultValue: Long,
) : LongRemoteParam {

    COINS_PER_PUZZLE(
        key = "coins_per_puzzle",
        defaultValue = 5L,
    ),
}

internal enum class TestDoubleParam(
    override val key: String,
    override val defaultValue: Double,
) : DoubleRemoteParam {

    REWARD_MULTIPLIER(
        key = "reward_multiplier",
        defaultValue = 1.5,
    ),
}

internal enum class TestStringParam(
    override val key: String,
    override val defaultValue: String,
) : StringRemoteParam {

    WELCOME_TITLE(
        key = "welcome_title",
        defaultValue = "Welcome",
    ),
}
