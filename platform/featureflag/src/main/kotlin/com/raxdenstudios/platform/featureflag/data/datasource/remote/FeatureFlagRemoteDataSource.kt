package com.raxdenstudios.platform.featureflag.data.datasource.remote

import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.data.ext.awaitAnswer
import com.raxdenstudios.platform.core.data.ext.awaitUnitAnswer
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.featureflag.domain.model.DoubleRemoteParam
import com.raxdenstudios.platform.featureflag.domain.model.Experiment
import com.raxdenstudios.platform.featureflag.domain.model.ExperimentAssignment
import com.raxdenstudios.platform.featureflag.domain.model.ExperimentVariant
import com.raxdenstudios.platform.featureflag.domain.model.FeatureFlag
import com.raxdenstudios.platform.featureflag.domain.model.LongRemoteParam
import com.raxdenstudios.platform.featureflag.domain.model.RemoteParam
import com.raxdenstudios.platform.featureflag.domain.model.StringRemoteParam
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The [FeatureFlag] and [RemoteParam] values and the [Experiment] groups, backed by Firebase Remote Config.
 *
 * [fetchAndActivate] runs once per process at app start: it sets the in-app defaults from the
 * default value of every registered flag and param (in a single call), applies the minimum fetch
 * interval and fetches and activates the remote values. Each of those three steps has its own 10
 * second timeout, so a full fetch can take up to about 30 seconds; this never delays reads beyond
 * [FIRST_ACTIVATION_TIMEOUT].
 *
 * A read made while the first activation is still in flight waits for it, at most
 * [FIRST_ACTIVATION_TIMEOUT] counted from that read. Once one read has timed out, or the activation
 * has finished (successfully or not), no later read waits: reads answer the last activated value, or
 * the flag's or param's default when none was ever fetched. An experiment has no default: it answers
 * [ExperimentAssignment.NotAssigned].
 *
 * Single instance: it holds the first activation gate and the timed-out mark shared by every read.
 */
internal interface FeatureFlagRemoteDataSource {

    /** Sets the in-app defaults, applies the fetch settings and activates the remote values. */
    suspend fun fetchAndActivate(): Answer<Unit, Failure>

    /**
     * Reads [flag] from the activated values. While the first activation is in flight, waits at most
     * two seconds for it; once one read has timed out, no later read waits. Fails only when reading the
     * value throws.
     */
    suspend fun isEnabled(
        flag: FeatureFlag,
    ): Answer<Boolean, Failure>

    /**
     * Reads [param] from the activated values, with the same first activation wait as [isEnabled].
     * Fails only when the value cannot be read as the param's type (e.g. a non-numeric console value
     * for a [LongRemoteParam]).
     */
    suspend fun <T : Any> getParam(
        param: RemoteParam<T>,
    ): Answer<T, Failure>

    /**
     * Reads the group of this installation in [experiment], with the same first activation wait as
     * [isEnabled]. Only a value that came from the backend counts as a group: an in-app default, or a
     * text that matches none of the experiment's variants, is [ExperimentAssignment.NotAssigned].
     * Fails only when reading the value throws.
     */
    suspend fun <V : ExperimentVariant> getExperimentAssignment(
        experiment: Experiment<V>,
    ): Answer<ExperimentAssignment<V>, Failure>
}

/**
 * @param remoteConfig The Firebase Remote Config instance the values are read from.
 * @param flags The app's flags, registered as in-app defaults.
 * @param minimumFetchInterval How long fetched values stay cached before a new fetch reaches the
 * backend.
 * @param params The app's typed params, registered as in-app defaults with the flags.
 */
internal class FeatureFlagRemoteDataSourceImpl(
    private val remoteConfig: FirebaseRemoteConfig,
    private val flags: List<FeatureFlag>,
    private val minimumFetchInterval: Duration,
    private val params: List<RemoteParam<*>> = emptyList(),
) : FeatureFlagRemoteDataSource {

    private val firstActivation = CompletableDeferred<Unit>()

    // Set once a read gave up waiting for the first activation, so later reads do not wait again.
    private val firstActivationTimedOut = AtomicBoolean(false)

    override suspend fun fetchAndActivate(): Answer<Unit, Failure> = try {
        applyDefaults()
            .coFlatMap { applySettings() }
            .coFlatMap { fetchAndActivateRemoteValues() }
    } finally {
        firstActivation.complete(Unit)
    }

    override suspend fun isEnabled(
        flag: FeatureFlag,
    ): Answer<Boolean, Failure> {
        awaitFirstActivation()
        return coRunCatching { readFlag(flag) }
            .thenFailure { error -> error.toUnknownError("Error reading feature flag ${flag.key}") }
    }

    override suspend fun <T : Any> getParam(
        param: RemoteParam<T>,
    ): Answer<T, Failure> {
        awaitFirstActivation()
        return coRunCatching { readParam(param) }
            .thenFailure { error -> error.toUnknownError("Error reading remote param ${param.key}") }
    }

    override suspend fun <V : ExperimentVariant> getExperimentAssignment(
        experiment: Experiment<V>,
    ): Answer<ExperimentAssignment<V>, Failure> {
        awaitFirstActivation()
        return coRunCatching { readAssignment(experiment) }
            .thenFailure { error -> error.toUnknownError("Error reading experiment ${experiment.key}") }
    }

    private suspend fun applyDefaults(): Answer<Unit, Failure> = remoteConfig.setDefaultsAsync(buildDefaults())
        .awaitUnitAnswer("Error setting feature flag defaults")

    private suspend fun applySettings(): Answer<Unit, Failure> = remoteConfig.setConfigSettingsAsync(buildSettings())
        .awaitUnitAnswer("Error configuring feature flags")

    private suspend fun fetchAndActivateRemoteValues(): Answer<Unit, Failure> = remoteConfig.fetchAndActivate()
        .awaitAnswer("Error fetching feature flags", FETCH_TIMEOUT)
        .then { }

    // Each read waits at most FIRST_ACTIVATION_TIMEOUT from its own start; once one read has timed out,
    // no later read waits.
    private suspend fun awaitFirstActivation() {
        if (firstActivation.isCompleted || firstActivationTimedOut.get()) return
        withTimeoutOrNull(FIRST_ACTIVATION_TIMEOUT) { firstActivation.await() }
            ?: firstActivationTimedOut.set(true)
    }

    // A STATIC source means the key was never fetched nor has an in-app default: use the flag's default.
    private fun readFlag(
        flag: FeatureFlag,
    ): Boolean {
        val value = remoteConfig.getValue(flag.key)
        return if (value.source == FirebaseRemoteConfig.VALUE_SOURCE_STATIC) flag.defaultValue else value.asBoolean()
    }

    // A STATIC source means the key was never fetched nor has an in-app default: use the param's default.
    // The cast is safe: each RemoteParam subtype fixes T to the type its branch reads.
    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> readParam(
        param: RemoteParam<T>,
    ): T {
        val value = remoteConfig.getValue(param.key)
        if (value.source == FirebaseRemoteConfig.VALUE_SOURCE_STATIC) return param.defaultValue
        val typed: Any = when (param) {
            is LongRemoteParam -> value.asLong()
            is DoubleRemoteParam -> value.asDouble()
            is StringRemoteParam -> value.asString()
        }
        return typed as T
    }

    // Only a REMOTE source is a group given by Firebase: a DEFAULT or STATIC one would count users that are
    // not in the test.
    private fun <V : ExperimentVariant> readAssignment(
        experiment: Experiment<V>,
    ): ExperimentAssignment<V> {
        val text = remoteConfig.getValue(experiment.key)
            .takeIf { value -> value.source == FirebaseRemoteConfig.VALUE_SOURCE_REMOTE }
            ?.asString()
            .orEmpty()
        return experiment.variants
            .firstOrNull { variant -> text.isNotBlank() && variant.value == text }
            ?.let { variant -> ExperimentAssignment.Assigned(variant) }
            ?: ExperimentAssignment.NotAssigned
    }

    private fun buildDefaults(): Map<String, Any> = flags.associate { flag -> flag.key to flag.defaultValue } +
        params.associate { param -> param.key to param.defaultValue }

    private fun buildSettings(): FirebaseRemoteConfigSettings = FirebaseRemoteConfigSettings.Builder()
        .setMinimumFetchIntervalInSeconds(minimumFetchInterval.inWholeSeconds)
        .setFetchTimeoutInSeconds(FETCH_TIMEOUT.inWholeSeconds)
        .build()

    private companion object {
        val FIRST_ACTIVATION_TIMEOUT = 2.seconds
        val FETCH_TIMEOUT = 10.seconds
    }
}
