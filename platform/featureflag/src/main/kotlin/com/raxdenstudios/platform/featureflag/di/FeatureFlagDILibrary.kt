package com.raxdenstudios.platform.featureflag.di

import com.raxdenstudios.platform.core.di.DILibrary
import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.featureflag.di.module.FeatureFlagDataDIModule
import com.raxdenstudios.platform.featureflag.di.module.FeatureFlagDomainDIModule
import com.raxdenstudios.platform.featureflag.domain.model.Experiment
import com.raxdenstudios.platform.featureflag.domain.model.FeatureFlag
import com.raxdenstudios.platform.featureflag.domain.model.RemoteParam
import kotlin.time.Duration

/**
 * DI entry point of the feature flags, typed remote params and A/B experiments, backed by Firebase
 * Remote Config. Exposes `IsFeatureFlagEnabledUseCase`, `GetRemoteParamUseCase`,
 * `GetExperimentVariantUseCase` and `FetchFeatureFlagsUseCase`; `FetchFeatureFlagsUseCase` must run
 * once at app start.
 *
 * Firebase types stay inside the data layer: callers only see the use cases, [FeatureFlag],
 * [RemoteParam] and [Experiment]. The app must have Firebase configured (`google-services.json` and the Google
 * Services plugin).
 *
 * @param flags Every flag the app declares. Each one is registered as a Remote Config in-app default
 * with its [FeatureFlag.defaultValue]; keys must be unique.
 * @param minimumFetchInterval How long fetched values stay cached before a new fetch reaches the
 * backend. Pass it from the app's own build type: a library `BuildConfig.DEBUG` is always `false`
 * for consumers. Must not be negative. Remote Config takes whole seconds, so any sub-second part is
 * truncated (e.g. `1.5.seconds` becomes 1 second).
 * @param params Every typed param the app declares (a `LongRemoteParam`, `DoubleRemoteParam` or
 * `StringRemoteParam`). Each one is registered as an in-app default with its
 * [RemoteParam.defaultValue], in the same call as the flags. Optional: apps that only use flags omit
 * it.
 * @param experiments Every A/B experiment the app declares. They are only validated here: they are
 * never registered as in-app defaults, because a default must not count as a group. Optional.
 * @throws IllegalArgumentException if [minimumFetchInterval] is negative, if a param key is repeated or
 * equal to a flag key, if an experiment key is repeated or equal to a flag or param key, or if an
 * experiment has a blank or repeated variant value.
 *
 * ## Setup
 *
 * 1. Declare the flags with an enum implementing [FeatureFlag]:
 *
 * ```kotlin
 * enum class AppFeatureFlag(
 *     override val key: String,
 *     override val defaultValue: Boolean,
 * ) : FeatureFlag {
 *
 *     PODCASTS(key = "podcasts_enabled", defaultValue = false),
 * }
 * ```
 *
 * 2. Register the library next to the other `DILibrary` instances. Debug builds use a zero interval
 * so a console change shows up on the next launch:
 *
 * ```kotlin
 * override fun provideLibs(): List<DILibrary> = listOf(
 *     FeatureFlagDILibrary(
 *         flags = AppFeatureFlag.entries,
 *         minimumFetchInterval = if (BuildConfig.DEBUG) Duration.ZERO else 1.hours,
 *     ),
 *     // ...
 * )
 * ```
 *
 * 3. Fetch once per process at app start by registering
 * [com.raxdenstudios.platform.featureflag.initializer.FeatureFlagInitializer] in the app's
 * androidx.startup provider. It depends on platform-core's `DIInitializer`, so Koin is started
 * first:
 *
 * ```xml
 * <meta-data
 *     android:name="com.raxdenstudios.platform.featureflag.initializer.FeatureFlagInitializer"
 *     android:value="androidx.startup" />
 * ```
 *
 * ## Usage
 *
 * ```kotlin
 * val enabled = isFeatureFlagEnabledUseCase(
 *     IsFeatureFlagEnabledUseCase.Params(AppFeatureFlag.PODCASTS),
 * ).getValueOrDefault(AppFeatureFlag.PODCASTS.defaultValue)
 * ```
 *
 * Typed params are declared the same way, implementing a [RemoteParam] subtype, passed as `params`
 * and read with `GetRemoteParamUseCase`:
 *
 * ```kotlin
 * FeatureFlagDILibrary(
 *     flags = AppFeatureFlag.entries,
 *     minimumFetchInterval = if (BuildConfig.DEBUG) Duration.ZERO else 12.hours,
 *     params = EconomyParam.entries,
 * )
 *
 * val coins = getRemoteParamUseCase(
 *     GetRemoteParamUseCase.Params(EconomyParam.COINS_PER_PUZZLE),
 * ).getValueOrDefault(EconomyParam.COINS_PER_PUZZLE.defaultValue)
 * ```
 *
 * Experiments implement [Experiment], are passed as `experiments` and are read with
 * `GetExperimentVariantUseCase`:
 *
 * ```kotlin
 * FeatureFlagDILibrary(
 *     flags = AppFeatureFlag.entries,
 *     minimumFetchInterval = if (BuildConfig.DEBUG) Duration.ZERO else 12.hours,
 *     experiments = listOf(ButtonColorExperiment),
 * )
 *
 * val assignment = getExperimentVariantUseCase(
 *     GetExperimentVariantUseCase.Params(ButtonColorExperiment),
 * ).getValueOrDefault(ExperimentAssignment.NotAssigned)
 * ```
 *
 * To add a flag or a param, add an entry to the app's enum and create the matching parameter in the
 * Firebase console. No change is needed in this library.
 */
class FeatureFlagDILibrary @JvmOverloads constructor(
    private val flags: List<FeatureFlag>,
    private val minimumFetchInterval: Duration,
    private val params: List<RemoteParam<*>> = emptyList(),
    private val experiments: List<Experiment<*>> = emptyList(),
) : DILibrary {

    init {
        require(!minimumFetchInterval.isNegative()) {
            "minimumFetchInterval must not be negative, was $minimumFetchInterval"
        }
        requireUniqueParamKeys()
        requireUniqueExperimentKeys()
        experiments.forEach { experiment -> requireValidVariants(experiment) }
    }

    override fun initialize() = Unit

    override fun getModules(): List<DIModule> = listOf(
        FeatureFlagDataDIModule(
            flags = flags,
            minimumFetchInterval = minimumFetchInterval,
            params = params,
        ),
        FeatureFlagDomainDIModule(),
    )

    // Flags are not checked against each other (as before params existed), so current apps keep working.
    private fun requireUniqueParamKeys() {
        val paramKeys = params.map { param -> param.key }
        val repeatedKeys = paramKeys.repeated()
        require(repeatedKeys.isEmpty()) { "params keys must be unique, repeated: $repeatedKeys" }
        val flagKeys = flags.map { flag -> flag.key }.toSet()
        val sharedKeys = paramKeys.filter { key -> key in flagKeys }.toSet()
        require(sharedKeys.isEmpty()) { "params keys must not match a flag key, shared: $sharedKeys" }
    }

    private fun requireUniqueExperimentKeys() {
        val experimentKeys = experiments.map { experiment -> experiment.key }
        val repeatedKeys = experimentKeys.repeated()
        require(repeatedKeys.isEmpty()) { "experiments keys must be unique, repeated: $repeatedKeys" }
        val otherKeys = flags.map { flag -> flag.key }.toSet() + params.map { param -> param.key }
        val sharedKeys = experimentKeys.filter { key -> key in otherKeys }
        require(sharedKeys.isEmpty()) { "experiments keys must not match a flag or param key, shared: $sharedKeys" }
    }

    private fun requireValidVariants(
        experiment: Experiment<*>,
    ) {
        val values = experiment.variants.map { variant -> variant.value }
        require(values.none { value -> value.isBlank() }) {
            "experiment ${experiment.key} variant values must not be blank"
        }
        val repeatedValues = values.repeated()
        require(repeatedValues.isEmpty()) {
            "experiment ${experiment.key} variant values must be unique, repeated: $repeatedValues"
        }
    }

    private fun List<String>.repeated(): Set<String> =
        groupingBy { text -> text }.eachCount().filterValues { count -> count > 1 }.keys
}
