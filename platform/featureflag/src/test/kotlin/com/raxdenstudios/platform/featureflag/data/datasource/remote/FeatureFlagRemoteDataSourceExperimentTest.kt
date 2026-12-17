package com.raxdenstudios.platform.featureflag.data.datasource.remote

import com.google.android.gms.tasks.OnCompleteListener
import com.google.android.gms.tasks.Task
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.google.firebase.remoteconfig.FirebaseRemoteConfigValue
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.featureflag.domain.model.ExperimentAssignment
import com.raxdenstudios.platform.featureflag.domain.model.RemoteParam
import com.raxdenstudios.platform.featureflag.domain.model.TestDoubleParam
import com.raxdenstudios.platform.featureflag.domain.model.TestExperiment
import com.raxdenstudios.platform.featureflag.domain.model.TestExperimentVariant
import com.raxdenstudios.platform.featureflag.domain.model.TestFeatureFlag
import com.raxdenstudios.platform.featureflag.domain.model.TestLongParam
import com.raxdenstudios.platform.featureflag.domain.model.TestStringParam
import io.mockk.CapturingSlot
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
internal class FeatureFlagRemoteDataSourceExperimentTest {

    private val remoteConfig: FirebaseRemoteConfig = mockk()
    private val defaultsTask: Task<Void> = mockk()
    private val settingsTask: Task<Void> = mockk()
    private val fetchTask: Task<Boolean> = mockk()
    private val value: FirebaseRemoteConfigValue = mockk()
    private val defaults = slot<Map<String, Any>>()
    private val settings = slot<FirebaseRemoteConfigSettings>()
    private val dataSource = FeatureFlagRemoteDataSourceImpl(
        remoteConfig = remoteConfig,
        flags = TestFeatureFlag.entries,
        minimumFetchInterval = 1.hours,
        params = TEST_PARAMS,
    )

    private fun <T> Task<T>.completeWith(
        result: T?,
        error: Exception? = null,
    ) {
        every { isSuccessful } returns (error == null)
        every { isCanceled } returns false
        every { this@completeWith.result } returns result
        every { exception } returns error
        every { addOnCompleteListener(any<OnCompleteListener<T>>()) } answers {
            firstArg<OnCompleteListener<T>>().onComplete(this@completeWith)
            this@completeWith
        }
    }

    // A Task that never completes by itself: the captured listener lets a test complete it later.
    private fun <T> Task<T>.stubPending(
        listener: CapturingSlot<OnCompleteListener<T>> = slot(),
    ): CapturingSlot<OnCompleteListener<T>> {
        every { addOnCompleteListener(capture(listener)) } returns this
        return listener
    }

    private fun stubSuccessfulFetch() {
        defaultsTask.completeWith(null)
        settingsTask.completeWith(null)
        fetchTask.completeWith(true)
        every { remoteConfig.setDefaultsAsync(capture(defaults)) } returns defaultsTask
        every { remoteConfig.setConfigSettingsAsync(capture(settings)) } returns settingsTask
        every { remoteConfig.fetchAndActivate() } returns fetchTask
    }

    private fun stubValue(
        source: Int = FirebaseRemoteConfig.VALUE_SOURCE_REMOTE,
        asBoolean: Boolean = true,
    ) {
        every { value.source } returns source
        every { value.asBoolean() } returns asBoolean
        every { remoteConfig.getValue(TestFeatureFlag.PODCASTS.key) } returns value
    }

    private fun stubExperimentValue(
        source: Int = FirebaseRemoteConfig.VALUE_SOURCE_REMOTE,
        text: String = "green",
    ): FirebaseRemoteConfigValue {
        val experimentValue: FirebaseRemoteConfigValue = mockk()
        every { experimentValue.source } returns source
        every { experimentValue.asString() } returns text
        every { remoteConfig.getValue(TestExperiment.key) } returns experimentValue
        return experimentValue
    }

    @Test
    fun `Given a remote value of each variant When getExperimentAssignment Then returns Assigned with it`() = runTest {
        stubSuccessfulFetch()
        dataSource.fetchAndActivate()

        TestExperimentVariant.entries.forEach { variant ->
            stubExperimentValue(text = variant.value)

            assertEquals(
                Answer.Success(ExperimentAssignment.Assigned(variant)),
                dataSource.getExperimentAssignment(TestExperiment),
            )
        }
    }

    @Test
    fun `Given a default source with a valid variant text When getExperimentAssignment Then returns NotAssigned`() =
        runTest {
            stubSuccessfulFetch()
            dataSource.fetchAndActivate()
            stubExperimentValue(source = FirebaseRemoteConfig.VALUE_SOURCE_DEFAULT, text = "green")

            assertEquals(
                Answer.Success(ExperimentAssignment.NotAssigned),
                dataSource.getExperimentAssignment(TestExperiment),
            )
        }

    @Test
    fun `Given a static source with a valid variant text When getExperimentAssignment Then returns NotAssigned`() =
        runTest {
            stubSuccessfulFetch()
            dataSource.fetchAndActivate()
            stubExperimentValue(source = FirebaseRemoteConfig.VALUE_SOURCE_STATIC, text = "green")

            assertEquals(
                Answer.Success(ExperimentAssignment.NotAssigned),
                dataSource.getExperimentAssignment(TestExperiment),
            )
        }

    @Test
    fun `Given a remote value that is not a variant When getExperimentAssignment Then returns NotAssigned`() = runTest {
        stubSuccessfulFetch()
        dataSource.fetchAndActivate()

        listOf("", "   ", "unknown", "GREEN", "Control").forEach { text ->
            stubExperimentValue(text = text)

            assertEquals(
                "text <$text>",
                Answer.Success(ExperimentAssignment.NotAssigned),
                dataSource.getExperimentAssignment(TestExperiment),
            )
        }
    }

    @Test
    fun `Given a value activated earlier and the fetch fails When getExperimentAssignment Then returns Assigned`() =
        runTest {
            stubSuccessfulFetch()
            fetchTask.completeWith(null, IllegalStateException("boom"))
            stubExperimentValue(text = "green")

            assertTrue(dataSource.fetchAndActivate() is Answer.Failure)

            assertEquals(
                Answer.Success(ExperimentAssignment.Assigned(TestExperimentVariant.GREEN)),
                dataSource.getExperimentAssignment(TestExperiment),
            )
            assertEquals(0L, currentTime)
        }

    @Test
    fun `Given a value activated earlier and the first activation never finishes When read Then returns Assigned`() =
        runTest {
            stubExperimentValue(text = "green")

            val read = async { dataSource.getExperimentAssignment(TestExperiment) }
            runCurrent()
            advanceTimeBy(2.seconds)
            runCurrent()

            assertEquals(
                Answer.Success(ExperimentAssignment.Assigned(TestExperimentVariant.GREEN)),
                read.await(),
            )
            assertEquals(2_000L, currentTime)
        }

    @Test
    fun `Given a read during the first activation When it activates a group Then returns that group`() = runTest {
        stubSuccessfulFetch()
        val before = stubExperimentValue(source = FirebaseRemoteConfig.VALUE_SOURCE_DEFAULT, text = "control")
        val after: FirebaseRemoteConfigValue = mockk()
        every { after.source } returns FirebaseRemoteConfig.VALUE_SOURCE_REMOTE
        every { after.asString() } returns "green"
        var activated = false
        every { remoteConfig.getValue(TestExperiment.key) } answers { if (activated) after else before }
        val listener = fetchTask.stubPending()
        every { fetchTask.isSuccessful } returns true
        every { fetchTask.isCanceled } returns false
        every { fetchTask.result } returns true
        val read = async { dataSource.getExperimentAssignment(TestExperiment) }
        val fetch = async { dataSource.fetchAndActivate() }
        runCurrent()
        advanceTimeBy(500)
        assertFalse(read.isCompleted)

        activated = true
        listener.captured.onComplete(fetchTask)
        runCurrent()

        assertEquals(Answer.Success(Unit), fetch.await())
        assertEquals(
            Answer.Success(ExperimentAssignment.Assigned(TestExperimentVariant.GREEN)),
            read.await(),
        )
        assertEquals(500L, currentTime)
    }

    @Test
    fun `Given no remote value and no fetch When getExperimentAssignment Then returns NotAssigned after 2 seconds`() =
        runTest {
            stubExperimentValue(source = FirebaseRemoteConfig.VALUE_SOURCE_DEFAULT, text = "green")

            val read = async { dataSource.getExperimentAssignment(TestExperiment) }
            runCurrent()
            advanceTimeBy(1.999.seconds)
            assertFalse(read.isCompleted)
            advanceTimeBy(1)
            runCurrent()

            assertEquals(Answer.Success(ExperimentAssignment.NotAssigned), read.await())
            assertEquals(2_000L, currentTime)
        }

    @Test
    fun `Given an experiment read timed out When read again Then it does not wait and sees the new value`() = runTest {
        val default = stubExperimentValue(source = FirebaseRemoteConfig.VALUE_SOURCE_DEFAULT)
        val remote: FirebaseRemoteConfigValue = mockk()
        every { remote.source } returns FirebaseRemoteConfig.VALUE_SOURCE_REMOTE
        every { remote.asString() } returns "control"
        val first = async { dataSource.getExperimentAssignment(TestExperiment) }
        advanceTimeBy(2.seconds)
        runCurrent()
        assertEquals(Answer.Success(ExperimentAssignment.NotAssigned), first.await())
        every { remoteConfig.getValue(TestExperiment.key) } returns remote

        val second = dataSource.getExperimentAssignment(TestExperiment)

        assertEquals(Answer.Success(ExperimentAssignment.Assigned(TestExperimentVariant.CONTROL)), second)
        assertEquals(2_000L, currentTime)
        assertEquals(FirebaseRemoteConfig.VALUE_SOURCE_DEFAULT, default.source)
    }

    @Test
    fun `Given a flag read timed out When getExperimentAssignment Then it does not wait again`() = runTest {
        stubValue(asBoolean = true)
        stubExperimentValue(text = "green")
        val first = async { dataSource.isEnabled(TestFeatureFlag.PODCASTS) }
        advanceTimeBy(2.seconds)
        runCurrent()
        assertTrue(first.isCompleted)

        val second = dataSource.getExperimentAssignment(TestExperiment)

        assertEquals(Answer.Success(ExperimentAssignment.Assigned(TestExperimentVariant.GREEN)), second)
        assertEquals(2_000L, currentTime)
    }

    @Test
    fun `Given an experiment read timed out When a flag is read Then it does not wait again`() = runTest {
        stubValue(asBoolean = true)
        stubExperimentValue(text = "green")
        val first = async { dataSource.getExperimentAssignment(TestExperiment) }
        advanceTimeBy(2.seconds)
        runCurrent()
        assertTrue(first.isCompleted)

        val second = dataSource.isEnabled(TestFeatureFlag.PODCASTS)

        assertEquals(Answer.Success(true), second)
        assertEquals(2_000L, currentTime)
    }

    @Test
    fun `Given getValue throws When getExperimentAssignment Then returns failure`() = runTest {
        stubSuccessfulFetch()
        dataSource.fetchAndActivate()
        every { remoteConfig.getValue(TestExperiment.key) } throws IllegalStateException("boom")

        assertTrue(dataSource.getExperimentAssignment(TestExperiment) is Answer.Failure)
    }

    @Test
    fun `Given every step succeeds When fetchAndActivate Then defaults never contain an experiment`() = runTest {
        stubSuccessfulFetch()

        dataSource.fetchAndActivate()

        val expectedKeys = TestFeatureFlag.entries.map { it.key } + TEST_PARAMS.map { it.key }
        assertEquals(expectedKeys.toSet(), defaults.captured.keys)
        assertFalse(defaults.captured.containsKey(TestExperiment.key))
    }

    private companion object {
        val TEST_PARAMS: List<RemoteParam<*>> = listOf(
            TestLongParam.COINS_PER_PUZZLE,
            TestDoubleParam.REWARD_MULTIPLIER,
            TestStringParam.WELCOME_TITLE,
        )
    }
}
