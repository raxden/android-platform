package com.raxdenstudios.platform.featureflag.di

import com.raxdenstudios.platform.featureflag.domain.model.LongRemoteParam
import com.raxdenstudios.platform.featureflag.domain.model.TestDoubleParam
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
}
