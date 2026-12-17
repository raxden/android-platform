package com.raxdenstudios.platform.device.modal

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.platform.ui.theme.ThemeProvider
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkAll
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for [ActivityModalHost].
 *
 * Locally the `ComposeView` is constructor-mocked and `setContent` never executes, so the answer can only
 * come from the lifecycle observer (the `onDestroyAnswer`) or from cancelling the awaiting coroutine. See
 * `InAppSharePromptImplTest` for why the whole view hierarchy is constructor-mocked.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class ActivityModalHostTest {

    private val themeProvider: ThemeProvider = mockk()
    private val observers = mutableListOf<LifecycleObserver>()
    private val lifecycle: Lifecycle = mockk {
        every { addObserver(capture(observers)) } just Runs
        every { removeObserver(any()) } just Runs
    }
    private val content: ViewGroup = mockk {
        every { addView(any<View>(), any<Int>(), any<Int>()) } just Runs
        every { removeView(any()) } just Runs
    }
    private val activity: ComponentActivity = mockk()
    private val host = ActivityModalHost(themeProvider)

    @Before
    fun setUp() {
        every { activity.lifecycle } returns lifecycle
        every { activity.findViewById<ViewGroup>(android.R.id.content) } returns content

        mockkConstructor(View::class)
        mockkConstructor(ViewGroup::class)
        mockkConstructor(AbstractComposeView::class)
        mockkConstructor(ComposeView::class)
        every { anyConstructed<ComposeView>().setClipChildren(any()) } just Runs
        every { anyConstructed<ComposeView>().setClipToPadding(any()) } just Runs
        every { anyConstructed<ComposeView>().setImportantForAccessibility(any()) } just Runs
        every { anyConstructed<ComposeView>().addOnAttachStateChangeListener(any()) } just Runs
        every { anyConstructed<ComposeView>().getTag(any()) } returns null
        every { anyConstructed<ComposeView>().setTag(any(), any()) } just Runs
        every { anyConstructed<ComposeView>().setViewCompositionStrategy(any()) } just Runs
        every { anyConstructed<ComposeView>().setContent(any()) } just Runs
        every { anyConstructed<ComposeView>().disposeComposition() } just Runs
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `Given show is called When it awaits an answer Then the observer is registered and the view is attached`() =
        runTest {
            val job = launch { host.show(activity, onDestroyAnswer = false) { } }
            runCurrent()

            verify { lifecycle.addObserver(any()) }
            verify { anyConstructed<ComposeView>().setContent(any()) }
            verify {
                content.addView(
                    any(),
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
            }
            job.cancel()
        }

    @Test
    fun `Given an open modal When the activity is destroyed Then show returns the onDestroyAnswer and detaches`() =
        runTest {
            var result: String? = null
            launch { result = host.show(activity, onDestroyAnswer = "destroyed") { } }
            runCurrent()

            capturedObserver().onDestroy(activity)
            advanceUntilIdle()

            assertThat(result).isEqualTo("destroyed")
            verify { lifecycle.removeObserver(observers.last()) }
            verify { content.removeView(any()) }
        }

    @Test
    fun `Given the modal resolved When it is detached Then the composition is disposed before the view is removed`() =
        runTest {
            launch { host.show(activity, onDestroyAnswer = false) { } }
            runCurrent()

            capturedObserver().onDestroy(activity)
            advanceUntilIdle()

            verifyOrder {
                anyConstructed<ComposeView>().disposeComposition()
                content.removeView(any())
            }
        }

    @Test
    fun `Given an open modal When the awaiting coroutine is cancelled Then the observer and view are removed`() =
        runTest {
            val job = launch { host.show(activity, onDestroyAnswer = false) { } }
            runCurrent()

            job.cancel()
            advanceUntilIdle()

            assertThat(job.isCancelled).isTrue()
            verify { lifecycle.removeObserver(observers.last()) }
            verifyOrder {
                anyConstructed<ComposeView>().disposeComposition()
                content.removeView(any())
            }
        }

    @Test
    fun `Given the view cannot be attached When show is called Then it throws and the observer and view are removed`() =
        runTest {
            val error = IllegalStateException("boom")
            every { content.addView(any<View>(), any<Int>(), any<Int>()) } throws error

            val result = runCatching { host.show(activity, onDestroyAnswer = false) { } }

            assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
            verify { lifecycle.removeObserver(observers.last()) }
            verify { content.removeView(any()) }
        }

    private fun capturedObserver(): DefaultLifecycleObserver = observers.last() as DefaultLifecycleObserver
}
