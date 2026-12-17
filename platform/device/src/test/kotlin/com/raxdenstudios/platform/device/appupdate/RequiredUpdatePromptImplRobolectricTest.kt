package com.raxdenstudios.platform.device.appupdate

import android.os.Looper
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.ui.theme.AppComposeTheme
import com.raxdenstudios.platform.ui.theme.Theme
import com.raxdenstudios.platform.ui.theme.ThemeProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
 * End-to-end test of [RequiredUpdatePromptImpl] with the real
 * [ActivityModalHost][com.raxdenstudios.platform.ui.modal.ActivityModalHost] and [AppUpdateActivities] over a real
 * resumed [ComponentActivity].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class RequiredUpdatePromptImplRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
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
    private val prompt = RequiredUpdatePromptImpl(
        activities = activities,
        illustration = { Text(ILLUSTRATION) },
        themeProvider = themeProvider,
    )
    private var clicks = 0
    private var hostComposeViews = 0

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `Given a resumed activity When show is called Then the texts and the Update button are displayed`() {
        show()

        composeTestRule.onNodeWithText("Update required").assertIsDisplayed()
        composeTestRule.onNodeWithText("no longer supported", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Update").assertIsDisplayed()
    }

    @Test
    fun `Given a custom illustration When show is called Then it is drawn`() {
        show()

        composeTestRule.onNodeWithText(ILLUSTRATION).assertIsDisplayed()
    }

    @Test
    fun `Given the screen is shown When Update is clicked Then it calls back and the screen stays`() {
        val result = show()

        composeTestRule.onNodeWithTag(RequiredUpdateTestTags.UPDATE).performClick()
        idle()

        assertThat(clicks).isEqualTo(1)
        composeTestRule.onNodeWithTag(RequiredUpdateTestTags.SCREEN).assertIsDisplayed()
        assertThat(result.isActive).isTrue()
    }

    @Test
    fun `Given the screen is shown When back is pressed Then the app goes to the background and the screen stays`() {
        val result = show()

        composeTestRule.runOnUiThread {
            val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
            dialog.onBackPressedDispatcher.onBackPressed()
        }
        idle()

        assertThat(shadowOf(composeTestRule.activity).isTaskMovedToBack).isTrue()
        composeTestRule.onNodeWithTag(RequiredUpdateTestTags.SCREEN).assertIsDisplayed()
        assertThat(result.isActive).isTrue()
    }

    @Test
    fun `Given the screen is shown When the activity is recreated Then it is shown again`() {
        val result = show()

        composeTestRule.activityRule.scenario.recreate()
        composeTestRule.activityRule.scenario.onActivity { activity ->
            activity.setContent { }
            activities.attach(activity)
        }
        idle()

        composeTestRule.onNodeWithTag(RequiredUpdateTestTags.SCREEN).assertIsDisplayed()
        assertThat(result.isActive).isTrue()
    }

    @Test
    fun `Given the screen is shown When the caller is cancelled Then the screen is removed`() {
        val result = show()

        result.cancel()
        idle()

        composeTestRule.onNodeWithTag(RequiredUpdateTestTags.SCREEN).assertDoesNotExist()
        assertThat(composeViewCount()).isEqualTo(hostComposeViews)
    }

    @Test
    fun `Given another activity resumes over the first When the first resumes again Then the screen follows it`() {
        show()
        val firstScreens = screensOf(composeTestRule.activity)
        assertThat(firstScreens).hasSize(1)

        val second = ActivityScenario.launch(ComponentActivity::class.java)
        var secondActivity: ComponentActivity? = null
        second.onActivity { activity ->
            activity.setContent { }
            activities.attach(activity)
            secondActivity = activity
        }
        composeTestRule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        idle()

        assertThat(screensOf(secondActivity!!)).hasSize(1)
        assertThat(screensOf(composeTestRule.activity)).isEmpty()

        composeTestRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        idle()

        assertThat(screensOf(composeTestRule.activity)).hasSize(1)
        assertThat(screensOf(secondActivity!!)).isEmpty()
        second.close()
    }

    @Test
    fun `Given the screen is shown When the same activity pauses and resumes Then the same screen stays`() {
        show()
        val before = screensOf(composeTestRule.activity)

        composeTestRule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        idle()
        composeTestRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        idle()

        val after = screensOf(composeTestRule.activity)
        assertThat(before).hasSize(1)
        assertThat(after).hasSize(1)
        assertThat(after.single()).isSameInstanceAs(before.single())
    }

    private fun screensOf(
        activity: ComponentActivity,
    ): List<ComposeView> {
        var screens = emptyList<ComposeView>()
        composeTestRule.runOnUiThread {
            val content = activity.findViewById<ViewGroup>(android.R.id.content)
            screens = (0 until content.childCount).map { content.getChildAt(it) }.filterIsInstance<ComposeView>()
                .drop(hostComposeViews)
        }
        return screens
    }

    private fun show(): Job {
        // Like any real activity, the host has its own content, which also installs the view tree owners.
        composeTestRule.setContent { }
        hostComposeViews = composeViewCount()
        activities.attach(composeTestRule.activity)
        val answer = CompletableDeferred<Answer.Failure<Failure>>()
        val job = scope.launch { answer.complete(prompt.show(onUpdateClick = { clicks++ })) }
        idle()
        return job
    }

    private fun idle() {
        repeat(IDLE_ROUNDS) {
            composeTestRule.waitForIdle()
            shadowOf(Looper.getMainLooper()).idle()
        }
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

        const val ILLUSTRATION = "custom illustration"
        const val IDLE_ROUNDS = 3
    }
}
