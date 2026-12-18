package com.raxdenstudios.platform.whatsnew.ui.prompt

import androidx.activity.ComponentActivity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class WhatsNewActivitiesTest {

    private val activities = WhatsNewActivities()

    private fun newActivity(): ComponentActivity = Robolectric.buildActivity(ComponentActivity::class.java).get()

    @Test
    fun `Given a new instance When asked Then it is not tracking`() {
        assertFalse(activities.isTracking)
    }

    @Test
    fun `Given a new instance When tracking starts Then it is tracking`() {
        activities.startTracking()

        assertTrue(activities.isTracking)
    }

    @Test
    fun `Given no activity is resumed When awaiting Then it waits until one resumes`() = runTest {
        val activity = newActivity()
        val awaited = async { activities.awaitResumed(ANY) }
        runCurrent()
        assertFalse(awaited.isCompleted)

        activities.onResumed(activity)
        runCurrent()

        assertTrue(awaited.isCompleted)
        assertSame(activity, awaited.await())
    }

    @Test
    fun `Given a resumed activity When awaiting Then it returns it at once`() = runTest {
        val activity = newActivity()
        activities.onResumed(activity)

        assertSame(activity, activities.awaitResumed(ANY))
    }

    @Test
    fun `Given a resumed activity When the same one pauses Then it is let go`() = runTest {
        val activity = newActivity()
        activities.onResumed(activity)
        activities.onPaused(activity)

        val awaited = async { activities.awaitResumed(ANY) }
        runCurrent()

        assertFalse(awaited.isCompleted)
        awaited.cancel()
    }

    @Test
    fun `Given a newer activity resumed When an older one pauses Then the newer one is kept`() = runTest {
        val older = newActivity()
        val newer = newActivity()
        activities.onResumed(older)
        activities.onResumed(newer)

        activities.onPaused(older)

        assertSame(newer, activities.awaitResumed(ANY))
    }

    @Test
    fun `Given an activity that was let go When it resumes again Then it is returned`() = runTest {
        val activity = newActivity()
        activities.onResumed(activity)
        activities.onPaused(activity)

        activities.onResumed(activity)

        assertSame(activity, activities.awaitResumed(ANY))
    }

    @Test
    fun `Given a rejected activity is resumed When awaiting Then it waits until an accepted one resumes`() = runTest {
        val rejected = newActivity()
        val accepted = newActivity()
        activities.onResumed(rejected)
        val awaited = async { activities.awaitResumed { it !== rejected } }
        runCurrent()
        assertFalse(awaited.isCompleted)

        activities.onResumed(accepted)
        runCurrent()

        assertTrue(awaited.isCompleted)
        assertSame(accepted, awaited.await())
    }

    private companion object {
        val ANY: (ComponentActivity) -> Boolean = { true }
    }
}
