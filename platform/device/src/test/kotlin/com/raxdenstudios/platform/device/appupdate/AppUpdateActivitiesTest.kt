package com.raxdenstudios.platform.device.appupdate

import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class AppUpdateActivitiesTest {

    private val lifecycle: Lifecycle = mockk {
        every { addObserver(any()) } just Runs
    }
    private val first: ComponentActivity = mockk {
        every { lifecycle } returns this@AppUpdateActivitiesTest.lifecycle
    }
    private val second: ComponentActivity = mockk()
    private val activities = AppUpdateActivities()

    @Test
    fun `Given an activity When attach is called Then the tracker observes its lifecycle`() {
        activities.attach(first)

        verify { lifecycle.addObserver(activities) }
    }

    @Test
    fun `Given no resumed activity When awaitResumed is called Then it suspends until one resumes`() = runTest {
        val awaited = async { activities.awaitResumed() }
        runCurrent()
        assertThat(awaited.isCompleted).isFalse()

        activities.onResume(first)
        runCurrent()

        assertThat(awaited.await()).isSameInstanceAs(first)
    }

    @Test
    fun `Given a resumed activity When it pauses Then it is let go`() = runTest {
        activities.onResume(first)
        activities.onPause(first)

        val awaited = async { activities.awaitResumed() }
        runCurrent()

        assertThat(awaited.isCompleted).isFalse()
        awaited.cancel()
    }

    @Test
    fun `Given a second activity resumed When the first one pauses late Then the second stays`() = runTest {
        activities.onResume(first)
        activities.onResume(second)
        activities.onPause(first)

        assertThat(activities.awaitResumed()).isSameInstanceAs(second)
    }

    @Test
    fun `Given a resumed activity When observeResumed is collected Then it emits it at once`() = runTest {
        activities.onResume(first)

        activities.observeResumed().test {
            assertThat(awaitItem()).isSameInstanceAs(first)
            expectNoEvents()
        }
    }

    @Test
    fun `Given the same activity pauses and resumes When observeResumed is collected Then it emits again`() = runTest {
        activities.onResume(first)

        activities.observeResumed().test {
            assertThat(awaitItem()).isSameInstanceAs(first)

            activities.onPause(first)
            expectNoEvents()
            activities.onResume(first)

            assertThat(awaitItem()).isSameInstanceAs(first)
        }
    }

    @Test
    fun `Given no activity resumed When hasResumed is called Then it is false`() {
        assertThat(activities.hasResumed()).isFalse()
    }

    @Test
    fun `Given a resumed activity When hasResumed is called Then it is true until it pauses`() {
        activities.onResume(first)
        assertThat(activities.hasResumed()).isTrue()

        activities.onPause(first)

        assertThat(activities.hasResumed()).isFalse()
    }
}
