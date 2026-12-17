package com.raxdenstudios.platform.consent.ui.consent.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import com.raxdenstudios.platform.consent.test.screenshot.SNAPSHOT_QUALIFIERS
import com.raxdenstudios.platform.consent.test.screenshot.SNAPSHOT_SDK
import com.raxdenstudios.platform.consent.test.screenshot.SnapshotTheme
import com.raxdenstudios.platform.consent.test.screenshot.captureSnapshots
import com.raxdenstudios.platform.consent.ui.consent.ConsentUIState
import com.raxdenstudios.platform.ui.theme.PreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LARGE_FONT_SCALE = 1.5f

/**
 * The data consent question. "No, thanks" and "Accept" must always have the same size, also when a long
 * translation or a large font makes a text wrap.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SNAPSHOT_SDK], qualifiers = SNAPSHOT_QUALIFIERS)
internal class ConsentShotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `Given Spanish Then the question and its two equal buttons fit in light and dark`() {
        captureQuestion(locale = "es")
        assertAnswerButtonsHaveTheSameSize()
        composeRule.onNodeWithTag(ConsentTestTags.EXTRA_MESSAGE).assertDoesNotExist()
    }

    @Test
    fun `Given German Then the two answer buttons have the same size`() {
        captureQuestion(locale = "de", themes = listOf(SnapshotTheme.LIGHT))
        assertAnswerButtonsHaveTheSameSize()
    }

    @Test
    fun `Given Russian Then the two answer buttons have the same size`() {
        captureQuestion(locale = "ru", themes = listOf(SnapshotTheme.LIGHT))
        assertAnswerButtonsHaveTheSameSize()
    }

    // A tall screen, so the capture shows the whole text and not only the part the scroll shows first.
    @Config(qualifiers = "+h1300dp")
    @Test
    fun `Given German and a large font Then the two answer buttons have the same size`() {
        composeRule.captureSnapshots(name = "consent_question_large_font", locale = "de", themes = LIGHT_ONLY) {
            WithFontScale(scale = LARGE_FONT_SCALE) {
                ConsentContent(uiState = question)
            }
        }
        assertAnswerButtonsHaveTheSameSize()
    }

    @Test
    fun `Given the user chooses separately in Spanish Then both switches start on and one button saves`() {
        composeRule.captureSnapshots(name = "consent_separately", locale = "es") {
            ConsentContent(uiState = separateChoices)
        }

        assertSwitchIsOn(ConsentTestTags.ANALYTICS)
        assertSwitchIsOn(ConsentTestTags.CRASH_REPORTS)
        composeRule.onNodeWithTag(ConsentTestTags.SAVE).assertExists()
    }

    @Test
    fun `Given the choose separately option is off Then there is no choose button, no switches and equal answers`() {
        composeRule.captureSnapshots(name = "consent_question_single_choice", locale = "es", themes = LIGHT_ONLY) {
            ConsentContent(uiState = question.copy(canChooseSeparately = false))
        }

        composeRule.onNodeWithTag(ConsentTestTags.CHOOSE_SEPARATELY).assertDoesNotExist()
        composeRule.onNodeWithTag(ConsentTestTags.ANALYTICS).assertDoesNotExist()
        composeRule.onNodeWithTag(ConsentTestTags.CRASH_REPORTS).assertDoesNotExist()
        composeRule.onNodeWithTag(ConsentTestTags.REJECT).assertExists()
        composeRule.onNodeWithTag(ConsentTestTags.ACCEPT).assertExists()
        assertAnswerButtonsHaveTheSameSize()
    }

    @Test
    fun `Given the choose separately option is on Then the choose button is drawn and no switches`() {
        composeRule.setContent {
            PreviewTheme {
                ConsentContent(uiState = question)
            }
        }

        composeRule.onNodeWithTag(ConsentTestTags.CHOOSE_SEPARATELY).assertExists()
        composeRule.onNodeWithTag(ConsentTestTags.ANALYTICS).assertDoesNotExist()
    }

    @Test
    fun `Given the extra message is empty Then the extra message node does not exist`() {
        composeRule.setContent {
            PreviewTheme {
                ConsentContent(uiState = question)
            }
        }

        composeRule.onNodeWithTag(ConsentTestTags.EXTRA_MESSAGE).assertDoesNotExist()
    }

    private fun captureQuestion(
        locale: String,
        themes: List<SnapshotTheme> = SnapshotTheme.entries,
    ) {
        composeRule.captureSnapshots(name = "consent_question", locale = locale, themes = themes) {
            ConsentContent(uiState = question)
        }
    }

    private fun assertSwitchIsOn(
        tag: String,
    ) {
        composeRule.onNode(isToggleable() and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true).assertIsOn()
    }

    private fun assertAnswerButtonsHaveTheSameSize() {
        val reject = composeRule.onNodeWithTag(ConsentTestTags.REJECT).fetchSemanticsNode().size
        val accept = composeRule.onNodeWithTag(ConsentTestTags.ACCEPT).fetchSemanticsNode().size

        assertEquals(reject, accept)
    }

    private companion object {
        val LIGHT_ONLY = listOf(SnapshotTheme.LIGHT)
        val question = ConsentUIState(
            canChooseSeparately = true,
            isAnalyticsAllowed = true,
            isCrashReportsAllowed = true,
        )
        val separateChoices = question.copy(isChoosingSeparately = true)
    }
}

@Composable
private fun WithFontScale(
    scale: Float,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalDensity provides Density(density = LocalDensity.current.density, fontScale = scale),
        content = content,
    )
}
