package com.raxdenstudios.platform.featureflag.di

import com.raxdenstudios.platform.featureflag.domain.model.Experiment
import com.raxdenstudios.platform.featureflag.domain.model.ExperimentVariant
import com.raxdenstudios.platform.featureflag.domain.model.LongRemoteParam
import com.raxdenstudios.platform.featureflag.domain.model.TestDoubleParam
import com.raxdenstudios.platform.featureflag.domain.model.TestExperiment
import com.raxdenstudios.platform.featureflag.domain.model.TestExperimentVariant
import com.raxdenstudios.platform.featureflag.domain.model.TestFeatureFlag
import com.raxdenstudios.platform.featureflag.domain.model.TestLongParam
import com.raxdenstudios.platform.featureflag.domain.model.TestStringParam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal class FeatureFlagDILibraryTest {

    @Test
    fun `Given a negative minimumFetchInterval When constructed Then throws IllegalArgumentException`() {
        try {
            FeatureFlagDILibrary(
                flags = TestFeatureFlag.entries,
                minimumFetchInterval = (-1).seconds,
            )
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("minimumFetchInterval must not be negative"))
        }
    }

    @Test
    fun `Given a zero minimumFetchInterval When constructed Then builds the modules`() {
        val library = FeatureFlagDILibrary(
            flags = TestFeatureFlag.entries,
            minimumFetchInterval = Duration.ZERO,
        )

        assertEquals(2, library.getModules().size)
    }

    @Test
    fun `Given a positive minimumFetchInterval When constructed Then builds the modules`() {
        val library = FeatureFlagDILibrary(
            flags = TestFeatureFlag.entries,
            minimumFetchInterval = 1.seconds,
        )

        assertEquals(2, library.getModules().size)
    }

    @Test
    fun `Given valid params When constructed Then builds the modules`() {
        val library = FeatureFlagDILibrary(
            flags = TestFeatureFlag.entries,
            minimumFetchInterval = 1.seconds,
            params = listOf(
                TestLongParam.COINS_PER_PUZZLE,
                TestDoubleParam.REWARD_MULTIPLIER,
                TestStringParam.WELCOME_TITLE,
            ),
        )

        assertEquals(2, library.getModules().size)
    }

    @Test
    fun `Given a repeated param key When constructed Then throws IllegalArgumentException`() {
        val repeated = object : LongRemoteParam {
            override val key = TestLongParam.COINS_PER_PUZZLE.key
            override val defaultValue = 1L
        }
        try {
            FeatureFlagDILibrary(
                flags = TestFeatureFlag.entries,
                minimumFetchInterval = 1.seconds,
                params = listOf(TestLongParam.COINS_PER_PUZZLE, repeated),
            )
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("params keys must be unique"))
        }
    }

    @Test
    fun `Given a param key equal to a flag key When constructed Then throws IllegalArgumentException`() {
        val clashing = object : LongRemoteParam {
            override val key = TestFeatureFlag.PODCASTS.key
            override val defaultValue = 1L
        }
        try {
            FeatureFlagDILibrary(
                flags = TestFeatureFlag.entries,
                minimumFetchInterval = 1.seconds,
                params = listOf(clashing),
            )
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("params keys must not match a flag key"))
        }
    }

    @Test
    fun `Given the old two argument call When constructed Then builds the modules`() {
        val library = FeatureFlagDILibrary(TestFeatureFlag.entries, 1.seconds)

        assertEquals(2, library.getModules().size)
    }

    @Test
    fun `Given the old three positional argument call with params When constructed Then builds the modules`() {
        val library = FeatureFlagDILibrary(
            TestFeatureFlag.entries,
            1.seconds,
            listOf(TestLongParam.COINS_PER_PUZZLE),
        )

        assertEquals(2, library.getModules().size)
    }

    @Test
    fun `Given valid experiments When constructed Then builds the modules`() {
        val library = FeatureFlagDILibrary(
            flags = TestFeatureFlag.entries,
            minimumFetchInterval = 1.seconds,
            params = listOf(TestLongParam.COINS_PER_PUZZLE),
            experiments = listOf(TestExperiment),
        )

        assertEquals(2, library.getModules().size)
    }

    @Test
    fun `Given a repeated experiment key When constructed Then throws IllegalArgumentException`() {
        assertConstructionFails(
            message = "experiments keys must be unique",
            experiments = listOf(TestExperiment, experiment(key = TestExperiment.key, values = listOf("a", "b"))),
        )
    }

    @Test
    fun `Given an experiment key equal to a flag key When constructed Then throws IllegalArgumentException`() {
        assertConstructionFails(
            message = "experiments keys must not match a flag or param key",
            experiments = listOf(experiment(key = TestFeatureFlag.PODCASTS.key, values = listOf("a", "b"))),
        )
    }

    @Test
    fun `Given an experiment key equal to a param key When constructed Then throws IllegalArgumentException`() {
        assertConstructionFails(
            message = "experiments keys must not match a flag or param key",
            params = listOf(TestLongParam.COINS_PER_PUZZLE),
            experiments = listOf(experiment(key = TestLongParam.COINS_PER_PUZZLE.key, values = listOf("a", "b"))),
        )
    }

    @Test
    fun `Given a blank variant value When constructed Then throws IllegalArgumentException`() {
        assertConstructionFails(
            message = "experiment exp_blank variant values must not be blank",
            experiments = listOf(experiment(key = "exp_blank", values = listOf("control", "  "))),
        )
    }

    @Test
    fun `Given a repeated variant value When constructed Then throws IllegalArgumentException`() {
        assertConstructionFails(
            message = "experiment exp_repeated variant values must be unique",
            experiments = listOf(experiment(key = "exp_repeated", values = listOf("control", "control"))),
        )
    }

    @Test
    fun `Given two experiments sharing variant values When constructed Then builds the modules`() {
        val library = FeatureFlagDILibrary(
            flags = TestFeatureFlag.entries,
            minimumFetchInterval = 1.seconds,
            experiments = listOf(
                TestExperiment,
                experiment(key = "exp_other", values = TestExperimentVariant.entries.map { it.value }),
            ),
        )

        assertEquals(2, library.getModules().size)
    }

    private fun assertConstructionFails(
        message: String,
        params: List<LongRemoteParam> = emptyList(),
        experiments: List<Experiment<*>>,
    ) {
        try {
            FeatureFlagDILibrary(
                flags = TestFeatureFlag.entries,
                minimumFetchInterval = 1.seconds,
                params = params,
                experiments = experiments,
            )
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains(message))
        }
    }

    private fun experiment(
        key: String,
        values: List<String>,
    ): Experiment<ExperimentVariant> = object : Experiment<ExperimentVariant> {
        override val key: String = key
        override val variants: List<ExperimentVariant> = values.map { text ->
            object : ExperimentVariant {
                override val value: String = text
            }
        }
    }
}
