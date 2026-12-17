package com.raxdenstudios.platform.consent.ui.gate

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import com.raxdenstudios.commons.android.provider.StringProvider
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.domain.GetConsentOptionsUseCase
import com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCase
import com.raxdenstudios.platform.consent.domain.SaveConsentUseCase
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentOptions
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.test.testFailure
import com.raxdenstudios.platform.consent.ui.consent.ConsentStateDelegateImpl
import com.raxdenstudios.platform.consent.ui.consent.ConsentTracker
import com.raxdenstudios.platform.consent.ui.consent.ConsentUIEvent
import com.raxdenstudios.platform.consent.ui.consent.ConsentViewModel
import com.raxdenstudios.platform.consent.ui.consent.view.ConsentTestTags
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.ui.EventDelegateImpl
import com.raxdenstudios.platform.ui.rememberDefaultScreenState
import com.raxdenstudios.platform.ui.theme.PreviewTheme
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class ConsentGateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val observeConsentStateUseCase: ObserveConsentStateUseCase = mockk()
    private val saveConsentUseCase: SaveConsentUseCase = mockk()

    private var contentCompositions = 0

    @After
    fun tearDown() {
        stopKoin()
    }

    private fun setContent(
        state: Flow<Answer<ConsentState, Failure>>,
    ) {
        every { observeConsentStateUseCase(any()) } returns state
        coEvery { saveConsentUseCase(any()) } returns Answer.Success(Unit)
        val stringProvider: StringProvider = mockk(relaxed = true)
        val getConsentOptionsUseCase: GetConsentOptionsUseCase = mockk()
        coEvery { getConsentOptionsUseCase(any()) } returns Answer.Success(ConsentOptions())
        startKoin {
            modules(
                module {
                    viewModel { ConsentGateViewModel(observeConsentStateUseCase) }
                    viewModel {
                        ConsentViewModel(
                            privacyPolicyUrl = "https://example.com/privacy",
                            getConsentOptionsUseCase = getConsentOptionsUseCase,
                            saveConsentUseCase = saveConsentUseCase,
                            stringProvider = stringProvider,
                            tracker = mockk<ConsentTracker>(relaxed = true),
                            stateDelegate = ConsentStateDelegateImpl(),
                            eventDelegate = EventDelegateImpl<ConsentUIEvent>(),
                        )
                    }
                },
            )
        }
        composeRule.setContent {
            PreviewTheme {
                ConsentGate(screenState = rememberDefaultScreenState()) {
                    AppContent()
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun AppContent() {
        contentCompositions++
        Box(modifier = Modifier.testTag(CONTENT_TAG)) { Text("app") }
    }

    private fun pending() = Answer.Success(ConsentState(Consent.denied, isPending = true))

    private fun open() = Answer.Success(ConsentState(Consent.granted, isPending = false))

    @Test
    fun `Given the state is not known yet When composed Then nothing is drawn`() {
        setContent(MutableSharedFlow())

        composeRule.onNodeWithTag(CONTENT_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
        assertEquals(0, contentCompositions)
    }

    @Test
    fun `Given a pending state When composed Then only the question is drawn and the content is not composed`() {
        setContent(MutableStateFlow(pending()))

        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()
        composeRule.onNodeWithTag(CONTENT_TAG).assertDoesNotExist()
        assertEquals(0, contentCompositions)
    }

    @Test
    fun `Given a state that is not pending When composed Then the content is drawn and the question is not`() {
        setContent(MutableStateFlow(open()))

        composeRule.onNodeWithTag(CONTENT_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
    }

    @Test
    fun `Given the state cannot be read When composed Then the content is drawn`() {
        setContent(MutableStateFlow(Answer.Failure(testFailure)))

        composeRule.onNodeWithTag(CONTENT_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
    }

    @Test
    fun `Given the question is shown When the user answers Then the content is drawn`() {
        val state = MutableStateFlow<Answer<ConsentState, Failure>>(pending())
        setContent(state)
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()

        state.value = open()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(CONTENT_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertDoesNotExist()
        assertTrue(contentCompositions > 0)
    }

    @Test
    fun `Given the content is shown When the state turns pending Then the content leaves`() {
        val state = MutableStateFlow<Answer<ConsentState, Failure>>(open())
        setContent(state)

        state.value = pending()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ConsentTestTags.SCREEN).assertIsDisplayed()
        assertFalse(composeRule.onAllNodesWithTagCount(CONTENT_TAG) > 0)
    }

    private fun ComposeContentTestRule.onAllNodesWithTagCount(
        tag: String,
    ): Int = onAllNodesWithTag(tag).fetchSemanticsNodes().size

    private companion object {
        const val CONTENT_TAG = "app_content"
    }
}
