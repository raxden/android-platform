package com.raxdenstudios.platform.featureflag.domain.model

/**
 * A typed value the app reads from Firebase Remote Config, tunable remotely without a release
 * (prices, rewards, thresholds, copy). On/off switches stay [FeatureFlag].
 *
 * Each param is a Remote Config parameter named [key]. When the parameter has never been fetched
 * (first launch offline, Remote Config unreachable), does not exist in the console or its value
 * cannot be read as the param's type, the param takes [defaultValue]. Every param passed to
 * [com.raxdenstudios.platform.featureflag.di.FeatureFlagDILibrary] is registered as an in-app default
 * in the same call as the flags.
 *
 * Sealed: apps implement one of [LongRemoteParam], [DoubleRemoteParam] or [StringRemoteParam],
 * usually with one enum per type, each entry with a key unique across every flag and param:
 *
 * ```kotlin
 * enum class EconomyParam(
 *     override val key: String,
 *     override val defaultValue: Long,
 * ) : LongRemoteParam {
 *
 *     COINS_PER_PUZZLE(key = "sb_coins_per_puzzle", defaultValue = 5),
 * }
 * ```
 *
 * Read it through [com.raxdenstudios.platform.featureflag.domain.GetRemoteParamUseCase]. The library
 * does not validate ranges: an app that needs bounds clamps the value it reads.
 *
 * @property key The Remote Config parameter name. It must match the key set in the Firebase console.
 * @property defaultValue The value used until a readable remote value has been activated.
 */
sealed interface RemoteParam<out T : Any> {

    val key: String

    val defaultValue: T
}

/**
 * A [RemoteParam] read as a whole number. A console value that is not a number (e.g. `"abc"` or
 * `"1.5"`) answers [defaultValue].
 */
interface LongRemoteParam : RemoteParam<Long>

/**
 * A [RemoteParam] read as a decimal number. A console value that is not a number answers
 * [defaultValue].
 */
interface DoubleRemoteParam : RemoteParam<Double>

/** A [RemoteParam] read as text. Any console value is valid text. */
interface StringRemoteParam : RemoteParam<String>
