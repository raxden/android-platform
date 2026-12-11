package com.raxdenstudios.platform.auth.initializer

import android.app.Activity
import android.app.Application
import android.content.Context
import android.util.Log
import androidx.activity.ComponentActivity
import com.raxdenstudios.platform.auth.activity.AuthActivityBinder
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import timber.log.Timber

internal class AuthActivityInitializerTest {

    private val binder: AuthActivityBinder = mockk(relaxed = true)
    private val callbacks = slot<Application.ActivityLifecycleCallbacks>()
    private val application: Application = mockk(relaxed = true)

    private val logs = mutableListOf<Pair<Int, String>>()
    private val tree = object : Timber.Tree() {
        override fun log(
            priority: Int,
            tag: String?,
            message: String,
            t: Throwable?,
        ) {
            logs.add(priority to message)
        }
    }

    @Before
    fun setUp() {
        Timber.plant(tree)
    }

    @After
    fun tearDown() {
        Timber.uprootAll()
        stopKoin()
    }

    @Test
    fun `Given an application When create is called Then the lifecycle callbacks are registered on it`() {
        createInitializer()

        verify(exactly = 1) { application.registerActivityLifecycleCallbacks(any()) }
    }

    @Test
    fun `Given a component activity When it is resumed Then it is attached to the binder`() {
        startAuthKoin()
        createInitializer()
        val activity: ComponentActivity = mockk()

        callbacks.captured.onActivityResumed(activity)

        verify(exactly = 1) { binder.attach(activity) }
    }

    @Test
    fun `Given a plain activity When it is resumed Then it is not attached`() {
        startAuthKoin()
        createInitializer()

        callbacks.captured.onActivityResumed(mockk<Activity>())

        verify(exactly = 0) { binder.attach(any()) }
    }

    @Test
    fun `Given a component activity When it is only created Then it is not attached`() {
        startAuthKoin()
        createInitializer()

        callbacks.captured.onActivityCreated(mockk<ComponentActivity>(), null)

        verify(exactly = 0) { binder.attach(any()) }
    }

    @Test
    fun `Given koin started without binder When resumed Then nothing is attached and nothing throws`() {
        startKoin { modules(module { }) }
        createInitializer()

        callbacks.captured.onActivityResumed(mockk<ComponentActivity>())

        verify(exactly = 0) { binder.attach(any()) }
    }

    @Test
    fun `Given koin not started When resumed Then nothing is attached and nothing throws`() {
        createInitializer()

        callbacks.captured.onActivityResumed(mockk<ComponentActivity>())

        verify(exactly = 0) { binder.attach(any()) }
    }

    @Test
    fun `Given koin not started When create is called Then callbacks are registered on the application`() {
        createInitializer()

        verify(exactly = 1) { application.registerActivityLifecycleCallbacks(any()) }
        assertNull(GlobalContext.getOrNull())
    }

    @Test
    fun `Given a binder loaded after an earlier resume When the next resume happens Then the activity is attached`() {
        startKoin { modules(module { }) }
        createInitializer()
        val activity: ComponentActivity = mockk()
        callbacks.captured.onActivityResumed(activity)
        verify(exactly = 0) { binder.attach(any()) }

        loadKoinModules(module { single { binder } })
        callbacks.captured.onActivityResumed(activity)

        verify(exactly = 1) { binder.attach(activity) }
    }

    @Test
    fun `Given two different component activities When each is resumed Then each one is attached`() {
        startAuthKoin()
        createInitializer()
        val first: ComponentActivity = mockk()
        val second: ComponentActivity = mockk()

        callbacks.captured.onActivityResumed(first)
        callbacks.captured.onActivityResumed(second)

        verifyOrder {
            binder.attach(first)
            binder.attach(second)
        }
    }

    @Test
    fun `Given koin not started When resumed once Then one warning is logged`() {
        createInitializer()

        callbacks.captured.onActivityResumed(mockk<ComponentActivity>())

        assertEquals(1, logs.size)
        assertEquals(Log.WARN, logs.single().first)
        assertTrue(logs.single().second.contains(MISSING_BINDER_TEXT))
        assertTrue(logs.single().second.contains("Failure.ResourceNotFound"))
    }

    @Test
    fun `Given koin started without binder When resumed twice Then exactly one warning is logged`() {
        startKoin { modules(module { }) }
        createInitializer()
        val activity: ComponentActivity = mockk()

        callbacks.captured.onActivityResumed(activity)
        callbacks.captured.onActivityResumed(activity)

        assertEquals(1, logs.size)
        assertTrue(logs.single().second.contains(MISSING_BINDER_TEXT))
    }

    @Test
    fun `Given a bound binder When resumed Then nothing is logged and the activity is attached`() {
        startAuthKoin()
        createInitializer()
        val activity: ComponentActivity = mockk()

        callbacks.captured.onActivityResumed(activity)

        assertTrue(logs.isEmpty())
        verify(exactly = 1) { binder.attach(activity) }
    }

    @Test
    fun `Given a binder loaded after a warned resume When resumed again Then it attaches and does not log again`() {
        startKoin { modules(module { }) }
        createInitializer()
        val activity: ComponentActivity = mockk()
        callbacks.captured.onActivityResumed(activity)
        assertEquals(1, logs.size)

        loadKoinModules(module { single { binder } })
        callbacks.captured.onActivityResumed(activity)

        assertEquals(1, logs.size)
        verify(exactly = 1) { binder.attach(activity) }
    }

    @Test
    fun `Given a plain activity and no binder When resumed Then nothing is logged`() {
        createInitializer()

        callbacks.captured.onActivityResumed(mockk<Activity>())

        assertTrue(logs.isEmpty())
    }

    @Test
    fun `Given two initializer instances without binder When each is resumed Then each warns once`() {
        val firstCallbacks = createCallbacks()
        val secondCallbacks = createCallbacks()
        val activity: ComponentActivity = mockk()

        firstCallbacks.onActivityResumed(activity)
        firstCallbacks.onActivityResumed(activity)
        secondCallbacks.onActivityResumed(activity)
        secondCallbacks.onActivityResumed(activity)

        assertEquals(2, logs.size)
    }

    @Test
    fun `When dependencies are requested Then they are empty`() {
        assertTrue(AuthActivityInitializer().dependencies().isEmpty())
    }

    private fun startAuthKoin() {
        startKoin { modules(module { single { binder } }) }
    }

    private fun createCallbacks(): Application.ActivityLifecycleCallbacks {
        createInitializer()
        return callbacks.captured
    }

    private fun createInitializer() {
        every { application.applicationContext } returns application
        every { application.registerActivityLifecycleCallbacks(capture(callbacks)) } returns Unit
        AuthActivityInitializer().create(application as Context)
    }

    private companion object {
        const val MISSING_BINDER_TEXT = "no AuthActivityBinder in Koin"
    }
}
