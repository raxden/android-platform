package com.raxdenstudios.platform.device.appupdate

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.CoroutineScopeProvider
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.inapp.InAppUpdate
import com.raxdenstudios.platform.device.inapp.InAppUpdateState
import com.raxdenstudios.platform.device.inapp.InAppUpdateTracker
import com.raxdenstudios.platform.ui.theme.AppComposeTheme
import com.raxdenstudios.platform.ui.theme.Theme
import com.raxdenstudios.platform.ui.theme.ThemeProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * End-to-end test of [DownloadedUpdatePromptImpl] with the real
 * [ActivityModalHost][com.raxdenstudios.platform.ui.modal.ActivityModalHost] and [AppUpdateActivities] over a real
 * resumed [ComponentActivity]: the dialog is composed and its buttons are clicked.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class DownloadedUpdatePromptImplRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val state = MutableStateFlow<InAppUpdateState>(InAppUpdateState.Idle)
    private val inAppUpdate: InAppUpdate = mockk {
        every { state } returns this@DownloadedUpdatePromptImplRobolectricTest.state
        coEvery { completeUpdate() } returns Answer.Success(Unit)
    }
    private val tracker: InAppUpdateTracker = mockk(relaxed = true)
    private val scopeProvider: CoroutineScopeProvider = mockk {
        every { main } returns scope
    }
    private val themeProvider = object : ThemeProvider {
        override val theme: MutableState<Theme> = mutableStateOf(Theme.Device)

        @Composable
        override fun Apply(
            content: @Composable () -> Unit,
        ) {
            AppComposeTheme(content = content)
        }
    }
    private val activities = AppUpdateActivities()
    private val prompt = DownloadedUpdatePromptImpl(inAppUpdate, activities, tracker, scopeProvider, themeProvider)

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `Given the update is not downloaded When start is called Then no dialog is shown`() {
        startOnScreen()

        state.value = InAppUpdateState.Downloading(bytesDownloaded = 5, totalBytes = 10)
        idle()

        composeTestRule.onNodeWithText(RESTART).assertDoesNotExist()
    }

    @Test
    fun `Given start was called When the update is downloaded Then the dialog is shown`() {
        startOnScreen()

        state.value = InAppUpdateState.Downloaded
        idle()

        composeTestRule.onNodeWithText("Update ready").assertIsDisplayed()
        composeTestRule.onNodeWithText(RESTART).assertIsDisplayed()
        composeTestRule.onNodeWithText(LATER).assertIsDisplayed()
    }

    @Test
    fun `Given the dialog is open When Restart is clicked Then it tracks the click and installs the update`() {
        showDialog()

        composeTestRule.onNodeWithText(RESTART).performClick()
        idle()

        verify(exactly = 1) { tracker.restartClicked() }
        coVerify(exactly = 1) { inAppUpdate.completeUpdate() }
        composeTestRule.onNodeWithText(RESTART).assertDoesNotExist()
    }

    @Test
    fun `Given the dialog is open When Later is clicked Then it tracks the dismissal and closes`() {
        showDialog()

        composeTestRule.onNodeWithText(LATER).performClick()
        idle()

        verify(exactly = 1) { tracker.restartDismissed() }
        verify(exactly = 0) { tracker.restartClicked() }
        coVerify(exactly = 0) { inAppUpdate.completeUpdate() }
        composeTestRule.onNodeWithText(RESTART).assertDoesNotExist()
    }

    @Test
    fun `Given the user chose Later When start is called again Then it is not asked again`() {
        showDialog()
        composeTestRule.onNodeWithText(LATER).performClick()
        idle()

        prompt.start()
        idle()

        composeTestRule.onNodeWithText(RESTART).assertDoesNotExist()
        verify(exactly = 1) { tracker.restartDismissed() }
    }

    @Test
    fun `Given the install fails When Restart is clicked Then the dialog asks again`() {
        coEvery { inAppUpdate.completeUpdate() } returns Answer.Failure(Failure.Unknown("install"))
        showDialog()

        composeTestRule.onNodeWithText(RESTART).performClick()
        idle()

        coVerify(exactly = 1) { inAppUpdate.completeUpdate() }
        composeTestRule.onNodeWithText(RESTART).assertIsDisplayed()
    }

    @Test
    fun `Given start is called twice When the update is downloaded Then one dialog is shown`() {
        startOnScreen()
        prompt.start()

        state.value = InAppUpdateState.Downloaded
        idle()

        composeTestRule.onAllNodesWithText(RESTART).assertCountEquals(1)
    }

    @Test
    fun `Given the dialog is open When stop is called Then the dialog is closed`() {
        showDialog()

        prompt.stop()
        idle()

        composeTestRule.onNodeWithText(RESTART).assertDoesNotExist()
        verify(exactly = 0) { tracker.restartDismissed() }
    }

    @Test
    fun `Given the dialog is open When the activity is destroyed Then it is shown on the next resumed one`() {
        showDialog()

        composeTestRule.activityRule.scenario.recreate()
        composeTestRule.activityRule.scenario.onActivity { activity ->
            activity.setContent { }
            activities.attach(activity)
        }
        idle()

        composeTestRule.onNodeWithText(RESTART).assertIsDisplayed()
        verify(exactly = 0) { tracker.restartDismissed() }
    }

    private fun showDialog() {
        startOnScreen()
        state.value = InAppUpdateState.Downloaded
        idle()
    }

    private fun startOnScreen() {
        // Like any real activity, the host has its own content, which also installs the view tree owners.
        composeTestRule.setContent { }
        activities.attach(composeTestRule.activity)
        prompt.start()
        idle()
    }

    private fun idle() {
        repeat(IDLE_ROUNDS) {
            composeTestRule.waitForIdle()
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private companion object {

        const val RESTART = "Restart"
        const val LATER = "Later"
        const val IDLE_ROUNDS = 3
    }
}
