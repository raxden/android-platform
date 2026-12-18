package com.raxdenstudios.platform.whatsnew.ui.prompt

import androidx.activity.ComponentActivity
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.internal.ComposableLambda
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.ui.modal.ActivityModalHost
import com.raxdenstudios.platform.ui.theme.DefaultThemeProvider
import com.raxdenstudios.platform.ui.theme.PreviewTheme
import com.raxdenstudios.platform.whatsnew.ui.sheet.WhatsNewCloseMethod
import com.raxdenstudios.platform.whatsnew.ui.sheet.WhatsNewSheetSamples
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The mocked host of [WhatsNewPromptImplTest] never runs the content lambda, so here the host captures it and
 * composes it for real in a compose rule, as the real host does when it attaches the sheet.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class WhatsNewPromptShownTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val modalHost: ActivityModalHost = mockk()
    private val activities = WhatsNewActivities()
    private val activity: ComponentActivity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()

    // Real resources: the sheet is composed for real and a fake icon id would throw while drawing it.
    private val release = WhatsNewSheetSamples.oneItem

    private var mounted by mutableStateOf<MountedContent?>(null)
    private var shownCount = 0
    private var shows = 0

    private val prompt = WhatsNewPromptImpl(
        activities = activities,
        canShowOver = { true },
        themeProvider = DefaultThemeProvider(),
        modalHost = modalHost,
    )

    private class MountedContent(
        val id: Int,
        val content: ComposableLambda,
    )

    // Composes the captured content like the real host (fresh composition per show), then answers.
    private fun hostAnswers(
        vararg answers: WhatsNewSheetAnswer,
    ) {
        val remaining = answers.toMutableList()
        coEvery { modalHost.show<Any?>(any(), any(), isNull(inverse = true)) } coAnswers {
            val content = arg<ComposableLambda>(2)
            shows++
            mounted = MountedContent(shows, content)
            composeRule.waitForIdle()
            remaining.removeAt(0)
        }
    }

    private fun setUpComposition() {
        composeRule.setContent {
            PreviewTheme {
                mounted?.let { current -> key(current.id) { current.content({ _: Any? -> }, currentComposer, 0) } }
            }
        }
    }

    @Test
    fun `Given the host answers Destroyed then Closed When shown Then onShown is called exactly once`() = runTest {
        setUpComposition()
        activities.startTracking()
        activities.onResumed(activity)
        hostAnswers(WhatsNewSheetAnswer.Destroyed, WhatsNewSheetAnswer.Closed(WhatsNewCloseMethod.BUTTON))

        val answer = prompt.show(release) { shownCount++ }

        assertEquals(Answer.Success(WhatsNewCloseMethod.BUTTON), answer)
        assertEquals(2, shows)
        assertEquals(1, shownCount)
    }

    @Test
    fun `Given the host answers Closed When shown Then onShown is called once when the sheet is composed`() = runTest {
        setUpComposition()
        activities.startTracking()
        activities.onResumed(activity)
        hostAnswers(WhatsNewSheetAnswer.Closed(WhatsNewCloseMethod.SWIPE))

        prompt.show(release) { shownCount++ }

        assertEquals(1, shownCount)
    }

    @Test
    fun `Given the activities are not tracked When shown Then onShown is never called`() = runTest {
        val answer = prompt.show(release) { shownCount++ }

        assertTrue(answer is Answer.Failure)
        assertEquals(0, shownCount)
    }

    @Test
    fun `Given the host throws before showing When shown Then onShown is never called`() = runTest {
        activities.startTracking()
        activities.onResumed(activity)
        coEvery { modalHost.show<Any?>(any(), any(), isNull(inverse = true)) } throws IllegalStateException("boom")

        val answer = prompt.show(release) { shownCount++ }

        assertTrue(answer is Answer.Failure)
        assertEquals(0, shownCount)
    }
}
