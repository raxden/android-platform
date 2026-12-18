package com.raxdenstudios.platform.whatsnew.initializer

import android.app.Activity
import android.content.Context
import androidx.activity.ComponentActivity
import com.raxdenstudios.platform.core.initializer.DIInitializer
import com.raxdenstudios.platform.whatsnew.ui.prompt.WhatsNewActivities
import io.mockk.mockk
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class WhatsNewInitializerTest {

    private val whatsNewActivities: WhatsNewActivities = mockk(relaxed = true)
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        stopKoin()
        startKoin { modules(module { single { whatsNewActivities } }) }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun `Given the initializer When it is created Then the activities start being tracked`() {
        WhatsNewInitializer().create(context)

        verify(exactly = 1) { whatsNewActivities.startTracking() }
    }

    @Test
    fun `Given the initializer When a ComponentActivity resumes Then it is reported as resumed`() {
        WhatsNewInitializer().create(context)
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()

        verify(exactly = 1) { whatsNewActivities.onResumed(controller.get()) }
        verify(exactly = 0) { whatsNewActivities.onPaused(any()) }
    }

    @Test
    fun `Given a resumed ComponentActivity When it pauses Then it is reported as paused`() {
        WhatsNewInitializer().create(context)
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()

        controller.pause()

        verify(exactly = 1) { whatsNewActivities.onPaused(controller.get()) }
    }

    @Test
    fun `Given the initializer When a plain Activity resumes and pauses Then it is ignored`() {
        WhatsNewInitializer().create(context)

        Robolectric.buildActivity(Activity::class.java).setup().pause()

        verify(exactly = 0) { whatsNewActivities.onResumed(any()) }
        verify(exactly = 0) { whatsNewActivities.onPaused(any()) }
    }

    @Test
    fun `When dependencies are requested Then DIInitializer is the only one`() {
        assertEquals(listOf(DIInitializer::class.java), WhatsNewInitializer().dependencies())
    }
}
