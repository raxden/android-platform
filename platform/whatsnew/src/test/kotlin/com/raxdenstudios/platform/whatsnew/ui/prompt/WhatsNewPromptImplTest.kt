package com.raxdenstudios.platform.whatsnew.ui.prompt

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.ui.modal.ActivityModalHost
import com.raxdenstudios.platform.ui.theme.DefaultThemeProvider
import com.raxdenstudios.platform.whatsnew.test.testRelease
import com.raxdenstudios.platform.whatsnew.ui.sheet.WhatsNewCloseMethod
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class WhatsNewPromptImplTest {

    private val modalHost: ActivityModalHost = mockk()
    private val activities = WhatsNewActivities()
    private val activity: ComponentActivity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    private val release = testRelease(version = "1.16.0")

    private val prompt = WhatsNewPromptImpl(
        activities = activities,
        canShowOver = { true },
        themeProvider = DefaultThemeProvider(),
        modalHost = modalHost,
    )

    // mockk's any() never matches a @Composable lambda argument, so `isNull(inverse = true)` stands for "any content".
    private fun answersWith(
        vararg answers: WhatsNewSheetAnswer,
    ) {
        val remaining = answers.toMutableList()
        coEvery { modalHost.show<Any?>(any(), any(), isNull(inverse = true)) } coAnswers { remaining.removeAt(0) }
    }

    private fun contentView(): View {
        activity.setContentView(View(activity))
        return activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
    }

    @Test
    fun `Given the host answers Destroyed then Closed with swipe When shown Then returns swipe after showing twice`() =
        runTest {
            activities.startTracking()
            activities.onResumed(activity)
            answersWith(WhatsNewSheetAnswer.Destroyed, WhatsNewSheetAnswer.Closed(WhatsNewCloseMethod.SWIPE))

            val answer = prompt.show(release) {}

            assertEquals(Answer.Success(WhatsNewCloseMethod.SWIPE), answer)
            coVerify(
                exactly = 2,
            ) { modalHost.show<Any?>(activity, WhatsNewSheetAnswer.Destroyed, isNull(inverse = true)) }
        }

    @Test
    fun `Given the host answers Closed with the button When shown Then returns button after showing once`() = runTest {
        activities.startTracking()
        activities.onResumed(activity)
        answersWith(WhatsNewSheetAnswer.Closed(WhatsNewCloseMethod.BUTTON))

        val answer = prompt.show(release) {}

        assertEquals(Answer.Success(WhatsNewCloseMethod.BUTTON), answer)
        coVerify(exactly = 1) { modalHost.show<Any?>(any(), any(), isNull(inverse = true)) }
    }

    @Test
    fun `Given the activities are not tracked When shown Then fails at once and the host is never shown`() = runTest {
        val answer = prompt.show(release) {}

        assertTrue(answer is Answer.Failure)
        coVerify(exactly = 0) { modalHost.show<Any?>(any(), any(), isNull(inverse = true)) }
    }

    @Test
    fun `Given the host throws When shown Then fails with Unknown`() = runTest {
        activities.startTracking()
        activities.onResumed(activity)
        coEvery { modalHost.show<Any?>(any(), any(), isNull(inverse = true)) } throws IllegalStateException("boom")

        val answer = prompt.show(release) {}

        assertTrue((answer as Answer.Failure).value is Failure.Unknown)
    }

    @Test
    fun `Given the sheet is open When it is closed Then the content behind is hidden only meanwhile`() = runTest {
        activities.startTracking()
        activities.onResumed(activity)
        val content = contentView()
        val before = content.importantForAccessibility
        var duringShow = -1
        coEvery { modalHost.show<Any?>(any(), any(), isNull(inverse = true)) } coAnswers {
            duringShow = content.importantForAccessibility
            WhatsNewSheetAnswer.Closed(WhatsNewCloseMethod.BACK)
        }

        prompt.show(release) {}

        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, duringShow)
        assertEquals(before, content.importantForAccessibility)
    }
}
