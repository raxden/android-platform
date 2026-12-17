package com.raxdenstudios.platform.device.permission

import android.os.Looper
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.android.compose.model.StringResource
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.domain.model.PermissionRationale
import com.raxdenstudios.platform.ui.theme.AppComposeTheme
import com.raxdenstudios.platform.ui.theme.Theme
import com.raxdenstudios.platform.ui.theme.ThemeProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/**
 * End-to-end test of [PermissionRationalePromptImpl] with the real [ActivityModalHost][com.raxdenstudios.platform.device.modal.ActivityModalHost],
 * [AttachedActivities] and a real resumed [ComponentActivity]. It covers what mocked views cannot: the dialog
 * is composed, a click completes the call, and the modal removes its own view from inside its click callback.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class PermissionRationalePromptImplRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val rationale = PermissionRationale(
        title = StringResource.PlainText("Microphone title"),
        message = StringResource.PlainText("Microphone message"),
        confirmLabel = StringResource.PlainText("Allow"),
        dismissLabel = StringResource.PlainText("Not now"),
    )
    private val themeProvider = object : ThemeProvider {
        override val theme: MutableState<Theme> = mutableStateOf(Theme.Device)

        @Composable
        override fun Apply(
            content: @Composable () -> Unit,
        ) {
            AppComposeTheme(content = content)
        }
    }
    private var hostComposeViews = 0
    private val attachedActivities = AttachedActivities()
    private val prompt = PermissionRationalePromptImpl(attachedActivities, themeProvider)

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `Given a resumed activity When show is called Then the app texts are displayed`() {
        show()

        listOf("Microphone title", "Microphone message", "Allow", "Not now").forEach {
            composeTestRule.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    fun `Given the dialog is open When confirm is clicked Then it returns true and the modal is gone`() {
        val result = show()

        composeTestRule.onNodeWithText("Allow").performClick()
        awaitResult(result)

        assertThat(result.awaited()).isEqualTo(Answer.Success(true))
        assertCleanedUp()
    }

    @Test
    fun `Given the dialog is open When dismiss is clicked Then it returns false and the modal is gone`() {
        val result = show()

        composeTestRule.onNodeWithText("Not now").performClick()
        awaitResult(result)

        assertThat(result.awaited()).isEqualTo(Answer.Success(false))
        assertCleanedUp()
    }

    @Test
    fun `Given the dialog is open When back is pressed Then it returns false and the modal is gone`() {
        val result = show()

        composeTestRule.runOnUiThread {
            val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
            dialog.onBackPressedDispatcher.onBackPressed()
        }
        awaitResult(result)

        assertThat(result.awaited()).isEqualTo(Answer.Success(false))
        assertCleanedUp()
    }

    @Test
    fun `Given the dialog is open When the activity is recreated Then it returns false`() {
        val result = show()

        composeTestRule.activityRule.scenario.recreate()
        awaitResult(result)

        assertThat(result.awaited()).isEqualTo(Answer.Success(false))
    }

    private fun show(): CompletableDeferred<Answer<Boolean, Failure>> {
        // Like any real activity, the host has its own content, which also installs the view tree owners.
        composeTestRule.setContent { }
        hostComposeViews = composeViewCount()
        attachedActivities.attach(composeTestRule.activity)
        val result = CompletableDeferred<Answer<Boolean, Failure>>()
        scope.launch { result.complete(prompt.show(rationale)) }
        composeTestRule.waitForIdle()
        return result
    }

    private fun awaitResult(
        result: CompletableDeferred<*>,
    ) {
        repeat(MAX_IDLE_ROUNDS) {
            if (result.isCompleted) return
            composeTestRule.waitForIdle()
            shadowOf(Looper.getMainLooper()).idle()
        }
        error("The prompt did not answer")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> CompletableDeferred<T>.awaited(): T = getCompleted()

    private fun assertCleanedUp() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Allow").assertDoesNotExist()
        assertThat(composeViewCount()).isEqualTo(hostComposeViews)
    }

    private fun composeViewCount(): Int {
        var count = -1
        composeTestRule.runOnUiThread {
            val content = composeTestRule.activity.findViewById<ViewGroup>(android.R.id.content)
            count = (0 until content.childCount).count { content.getChildAt(it) is ComposeView }
        }
        return count
    }

    private companion object {

        const val MAX_IDLE_ROUNDS = 20
    }
}
