package com.raxdenstudios.platform.consent.ui.prompt

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.raxdenstudios.commons.android.provider.StringProvider
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.R
import com.raxdenstudios.platform.consent.di.module.ConsentUIDIModule
import com.raxdenstudios.platform.consent.domain.GetConsentOptionsUseCase
import com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCase
import com.raxdenstudios.platform.consent.domain.RequestConsentUseCase
import com.raxdenstudios.platform.consent.domain.RequestConsentUseCaseImpl
import com.raxdenstudios.platform.consent.domain.SaveConsentUseCase
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentOptions
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.test.testFailure
import com.raxdenstudios.platform.consent.ui.consent.ConsentTracker
import com.raxdenstudios.platform.consent.ui.consent.view.ConsentTestTags
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.ui.theme.DefaultThemeProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
internal class ConsentPromptTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private val state = MutableStateFlow<Answer<ConsentState, Failure>>(PENDING)
    private val observeConsentStateUseCase: ObserveConsentStateUseCase = mockk()
    private val saveConsentUseCase: SaveConsentUseCase = mockk()
    private val getConsentOptionsUseCase: GetConsentOptionsUseCase = mockk()
    private val stringProvider: StringProvider = mockk(relaxed = true)
    private lateinit var koin: Koin
    private lateinit var activities: ConsentActivities
    private lateinit var prompt: ConsentPrompt
    private lateinit var controller: ActivityController<AppActivity>
    private val lifecycleCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityResumed(
            activity: Activity,
        ) {
            if (activity is ComponentActivity) activities.onResumed(activity)
        }

        override fun onActivityPaused(
            activity: Activity,
        ) {
            if (activity is ComponentActivity) activities.onPaused(activity)
        }

        override fun onActivityCreated(
            activity: Activity,
            savedInstanceState: Bundle?,
        ) = Unit
        override fun onActivityStarted(
            activity: Activity,
        ) = Unit
        override fun onActivityStopped(
            activity: Activity,
        ) = Unit
        override fun onActivitySaveInstanceState(
            activity: Activity,
            outState: Bundle,
        ) = Unit
        override fun onActivityDestroyed(
            activity: Activity,
        ) = Unit
    }

    @Before
    fun setUp() {
        stopKoin()
        every { observeConsentStateUseCase(any()) } returns state
        coEvery { getConsentOptionsUseCase(any()) } returns Answer.Success(ConsentOptions())
        coEvery { saveConsentUseCase(any()) } coAnswers {
            state.value = ANSWERED
            Answer.Success(Unit)
        }
        every { stringProvider.getString(R.string.consent_open_link_error) } returns LINK_ERROR
        koin = startKoin {
            modules(
                ConsentUIDIModule(
                    PRIVACY_POLICY_URL,
                    { it !is AlarmActivity },
                ) { Box(Modifier.size(24.dp).testTag(ILLUSTRATION_TAG)) }.get(),
                module {
                    single { getConsentOptionsUseCase }
                    single { saveConsentUseCase }
                    single { stringProvider }
                    factory<ConsentTracker> { mockk(relaxed = true) }
                },
            )
        }.koin
        activities = koin.get()
        activities.startTracking()
        prompt = koin.get()
        appBackCount = 0
        application().registerActivityLifecycleCallbacks(lifecycleCallbacks)
    }

    @After
    fun tearDown() {
        scope.cancel()
        application().unregisterActivityLifecycleCallbacks(lifecycleCallbacks)
        stopKoin()
    }

    private fun application(): Application = ApplicationProvider.getApplicationContext()

    private fun launchApp(): ComponentActivity {
        controller = Robolectric.buildActivity(AppActivity::class.java)
        return controller.setup().get()
    }

    private val activity: ComponentActivity get() = controller.get()

    private fun showPrompt(): Job = scope.launch(start = CoroutineStart.UNDISPATCHED) { prompt.show() }

    private fun content(
        activity: ComponentActivity = this.activity,
    ): ViewGroup = activity.findViewById(android.R.id.content)

    @Test
    fun `Given a resumed activity When the question is shown Then it is drawn over the app content`() {
        launchApp()

        showPrompt()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()
        composeRule.onNodeWithTag(APP_TAG).assertExists()
        assertEquals(2, content().childCount)
    }

    @Test
    fun `Given the activities are not tracked When the question is shown Then it fails and nothing is drawn`() =
        runTest {
            launchApp()
            val untracked = ConsentPromptImpl(
                ConsentActivities(),
                canShowOver = { true },
                illustration = {},
                themeProvider = DefaultThemeProvider(),
            )

            untracked.show()

            composeRule.waitForIdle()
            composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
            assertEquals(1, content().childCount)
        }

    @Test
    fun `Given a pending state and activities not tracked When the use case asks Then it returns a failure`() =
        runTest {
            launchApp()
            val untracked = ConsentPromptImpl(
                ConsentActivities(),
                canShowOver = { true },
                illustration = {},
                themeProvider = DefaultThemeProvider(),
            )

            val result = RequestConsentUseCaseImpl(observeConsentStateUseCase, untracked)(RequestConsentUseCase.Params)

            assertTrue(result is Answer.Failure)
            composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
        }

    @Test
    fun `Given the illustration given to the DI module When the question is shown Then that one is drawn`() {
        launchApp()

        showPrompt()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ILLUSTRATION_TAG).assertIsDisplayed()
    }

    @Test
    fun `Given no activity is resumed When the question is shown Then it waits until one resumes`() {
        showPrompt()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()

        launchApp()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun `Given the question is shown When the activity is recreated Then it is drawn again with the choices kept`() {
        launchApp()
        showPrompt()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ConsentTestTags.CHOOSE_SEPARATELY).performClick()
        composeRule.onToggle(ConsentTestTags.ANALYTICS).performClick()
        composeRule.onToggle(ConsentTestTags.ANALYTICS).assertIsOff()

        controller.recreate()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()
        composeRule.onToggle(ConsentTestTags.ANALYTICS).assertIsOff()
    }

    @Test
    fun `Given the question is shown When the caller is cancelled Then it is removed`() {
        launchApp()
        val job = showPrompt()
        composeRule.waitForIdle()

        job.cancel()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
        assertEquals(1, content().childCount)
    }

    @Test
    fun `Given the app views have an accessibility mode When asking and cancelling Then it is hidden and restored`() {
        launchApp()
        val appView = content().getChildAt(0)
        appView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES

        val job = showPrompt()
        composeRule.waitForIdle()
        val whileShown = appView.importantForAccessibility
        job.cancel()
        composeRule.waitForIdle()

        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, whileShown)
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, appView.importantForAccessibility)
    }

    @Test
    fun `Given the question is shown When going back Then the app handler is not reached and the activity stays`() {
        launchApp()
        showPrompt()
        composeRule.waitForIdle()

        activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()

        assertEquals(0, appBackCount)
        assertFalse(activity.isFinishing)
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun `Given the question is gone When going back Then the app handler is reached`() {
        launchApp()
        val job = showPrompt()
        composeRule.waitForIdle()
        job.cancel()
        composeRule.waitForIdle()

        activity.onBackPressedDispatcher.onBackPressed()

        assertEquals(1, appBackCount)
    }

    @Test
    fun `Given no app can open the privacy link When tapping it Then a snackbar explains it`() {
        shadowOf(application()).checkActivities(true)
        launchApp()
        showPrompt()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ConsentTestTags.PRIVACY_POLICY).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(LINK_ERROR).assertIsDisplayed()
    }

    @Test
    fun `Given the use case asks When the user accepts Then the answer is saved and the use case returns`() {
        val useCase = RequestConsentUseCaseImpl(observeConsentStateUseCase, prompt)
        launchApp()
        val result = scope.async(start = CoroutineStart.UNDISPATCHED) { useCase(RequestConsentUseCase.Params) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()
        assertFalse(result.isCompleted)

        composeRule.onNodeWithTag(ConsentTestTags.ACCEPT).performClick()
        composeRule.waitForIdle()

        coVerify(exactly = 1) { saveConsentUseCase(SaveConsentUseCase.Params(Consent.granted)) }
        assertTrue(result.isCompleted)
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
        assertEquals(1, content().childCount)
    }

    @Test
    fun `Given the answer cannot be saved When the user accepts Then the question stays`() {
        coEvery { saveConsentUseCase(any()) } returns Answer.Failure(testFailure)
        val useCase = RequestConsentUseCaseImpl(observeConsentStateUseCase, prompt)
        launchApp()
        val result = scope.async(start = CoroutineStart.UNDISPATCHED) { useCase(RequestConsentUseCase.Params) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ConsentTestTags.ACCEPT).performClick()
        composeRule.waitForIdle()

        assertFalse(result.isCompleted)
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()
        result.cancel()
    }

    @Test
    fun `Given a rejected activity is on screen When the question is requested Then it waits for an accepted one`() {
        val alarm = Robolectric.buildActivity(AlarmActivity::class.java).setup().get()

        showPrompt()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
        assertEquals(1, content(alarm).childCount)
        val app = launchApp()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()
        assertEquals(2, content(app).childCount)
        assertEquals(1, content(alarm).childCount)
    }

    @Test
    fun `Given the question is on an accepted activity When it is destroyed behind a rejected one Then it waits`() {
        launchApp()
        val first = controller
        showPrompt()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()
        val alarm = Robolectric.buildActivity(AlarmActivity::class.java).setup().get()

        first.pause().stop().destroy()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
        assertEquals(1, content(alarm).childCount)
        val app = launchApp()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()
        assertEquals(2, content(app).childCount)
        assertEquals(1, content(alarm).childCount)
    }

    @Test
    fun `Given the filter throws When the question is shown Then it returns an unknown failure and draws nothing`() =
        runTest {
            val tracked = ConsentActivities().apply { startTracking() }
            val app = launchApp()
            tracked.onResumed(app)
            val throwing = ConsentPromptImpl(
                tracked,
                canShowOver = { error("filter failed") },
                illustration = {},
                themeProvider = DefaultThemeProvider(),
            )

            val result = throwing.show()

            assertTrue(result.value is Failure.Unknown)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
            assertEquals(1, content(app).childCount)
        }

    @Test
    fun `Given it waits for an accepted activity When the caller is cancelled Then it ends and nothing is drawn`() {
        val alarm = Robolectric.buildActivity(AlarmActivity::class.java).setup().get()
        val job = showPrompt()
        composeRule.waitForIdle()
        assertTrue(job.isActive)

        job.cancel()
        composeRule.waitForIdle()
        val app = launchApp()
        composeRule.waitForIdle()

        assertTrue(job.isCancelled)
        assertFalse(job.isActive)
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
        assertEquals(1, content(alarm).childCount)
        assertEquals(1, content(app).childCount)
    }

    private fun ComposeTestRule.onToggle(
        tag: String,
    ) = onNode(isToggleable() and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)

    internal class AppActivity : ComponentActivity() {

        override fun onCreate(
            savedInstanceState: Bundle?,
        ) {
            super.onCreate(savedInstanceState)
            setContent {
                BackHandler { appBackCount++ }
                Box(Modifier.testTag(APP_TAG)) { Text("app") }
            }
        }
    }

    internal class AlarmActivity : ComponentActivity() {

        override fun onCreate(
            savedInstanceState: Bundle?,
        ) {
            super.onCreate(savedInstanceState)
            setContent { Text("alarm") }
        }
    }

    private companion object {
        var appBackCount = 0
        const val APP_TAG = "app_content"
        const val ILLUSTRATION_TAG = "custom_illustration"
        const val LINK_ERROR = "No app can open this link"
        const val PRIVACY_POLICY_URL = "https://example.com/privacy"
        val PENDING = Answer.Success(ConsentState(Consent.denied, isPending = true))
        val ANSWERED = Answer.Success(ConsentState(Consent.granted, isPending = false))
    }
}
