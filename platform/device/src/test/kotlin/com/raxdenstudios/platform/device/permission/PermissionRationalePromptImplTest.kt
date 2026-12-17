package com.raxdenstudios.platform.device.permission

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.android.compose.model.StringResource
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.domain.model.PermissionRationale
import com.raxdenstudios.platform.device.inapp.isNoResumedActivity
import com.raxdenstudios.platform.ui.theme.ThemeProvider
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for [PermissionRationalePromptImpl]. The `ComposeView` is constructor-mocked as in
 * `InAppSharePromptImplTest`, so the answer comes from the lifecycle observer or from cancellation.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class PermissionRationalePromptImplTest {

    private val rationale = PermissionRationale(
        title = StringResource.PlainText("title"),
        message = StringResource.PlainText("message"),
        confirmLabel = StringResource.PlainText("confirm"),
        dismissLabel = StringResource.PlainText("dismiss"),
    )
    private val themeProvider: ThemeProvider = mockk()
    private val attachedActivities: AttachedActivities = mockk()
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
    private val prompt = PermissionRationalePromptImpl(attachedActivities, themeProvider)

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
    fun `Given an alive activity When hasActivity is called Then it is true`() {
        every { attachedActivities.hasAlive() } returns true

        assertThat(prompt.hasActivity()).isTrue()
    }

    @Test
    fun `Given no alive activity When hasActivity is called Then it is false`() {
        every { attachedActivities.hasAlive() } returns false

        assertThat(prompt.hasActivity()).isFalse()
    }

    @Test
    fun `Given no resumed activity When show is called Then it fails with no resumed activity`() = runTest {
        every { attachedActivities.resumed() } returns null

        val result = prompt.show(rationale)

        assertThat(result).isInstanceOf(Answer.Failure::class.java)
        assertThat((result as Answer.Failure).value.isNoResumedActivity()).isTrue()
        verify(exactly = 0) { lifecycle.addObserver(any()) }
    }

    @Test
    fun `Given an open modal When the activity is destroyed Then show returns Success false`() = runTest {
        every { attachedActivities.resumed() } returns activity
        var result: Answer<Boolean, Failure>? = null
        launch { result = prompt.show(rationale) }
        runCurrent()

        (observers.last() as DefaultLifecycleObserver).onDestroy(activity)
        advanceUntilIdle()

        assertThat(result).isEqualTo(Answer.Success(false))
    }

    @Test
    fun `Given the modal cannot be shown When show is called Then it fails with Unknown`() = runTest {
        every { attachedActivities.resumed() } returns activity
        val boom = IllegalStateException("boom")
        every { lifecycle.addObserver(any()) } throws boom

        val result = prompt.show(rationale)

        assertThat(result).isInstanceOf(Answer.Failure::class.java)
        val failure = (result as Answer.Failure).value
        assertThat(failure).isInstanceOf(Failure.Unknown::class.java)
        assertThat((failure as Failure.Unknown).cause).isSameInstanceAs(boom)
    }

    @Test
    fun `Given an open modal When the awaiting coroutine is cancelled Then the cancellation is rethrown`() = runTest {
        every { attachedActivities.resumed() } returns activity
        var result: Answer<Boolean, Failure>? = null
        val job = launch { result = prompt.show(rationale) }
        runCurrent()

        job.cancel()
        advanceUntilIdle()

        assertThat(job.isCancelled).isTrue()
        assertThat(result).isNull()
        verify { content.removeView(any()) }
    }
}
