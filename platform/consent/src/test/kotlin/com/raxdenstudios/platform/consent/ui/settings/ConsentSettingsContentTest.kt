package com.raxdenstudios.platform.consent.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.raxdenstudios.platform.ui.theme.PreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class ConsentSettingsContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<ConsentSettingsAction>()

    private fun setContent(
        switches: ConsentSwitches,
    ) {
        composeRule.setContent {
            PreviewTheme {
                ConsentSettingsContent(
                    uiState = ConsentSettingsUIState(switches = switches),
                    onAction = { action -> actions += action },
                )
            }
        }
    }

    private fun clickSwitchOf(
        tag: String,
    ) {
        composeRule.onNode(isToggleable() and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true).performClick()
    }

    @Test
    fun `Given the switches are unknown When composed Then nothing is drawn`() {
        setContent(ConsentSwitches.Unknown)

        composeRule.onNodeWithTag(ConsentSettingsTestTags.SECTION).assertDoesNotExist()
        composeRule.onNodeWithTag(ConsentSettingsTestTags.ANALYTICS).assertDoesNotExist()
        composeRule.onNodeWithTag(ConsentSettingsTestTags.CRASH_REPORTS).assertDoesNotExist()
    }

    @Test
    fun `Given known switches When composed Then the section and both switches are drawn`() {
        setContent(ConsentSwitches.Known(isAnalyticsAllowed = true, isCrashReportsAllowed = false))

        composeRule.onNodeWithTag(ConsentSettingsTestTags.SECTION).assertIsDisplayed()
        composeRule.onNodeWithTag(ConsentSettingsTestTags.ANALYTICS).assertIsDisplayed()
        composeRule.onNodeWithTag(ConsentSettingsTestTags.CRASH_REPORTS).assertIsDisplayed()
    }

    @Test
    fun `Given known switches When the analytics one is clicked Then OnAnalyticsChanged is sent`() {
        setContent(ConsentSwitches.Known(isAnalyticsAllowed = false, isCrashReportsAllowed = false))

        clickSwitchOf(ConsentSettingsTestTags.ANALYTICS)

        assertEquals(listOf<ConsentSettingsAction>(ConsentSettingsAction.OnAnalyticsChanged(isAllowed = true)), actions)
    }

    @Test
    fun `Given known switches When the crash reports one is clicked Then OnCrashReportsChanged is sent`() {
        setContent(ConsentSwitches.Known(isAnalyticsAllowed = true, isCrashReportsAllowed = true))

        clickSwitchOf(ConsentSettingsTestTags.CRASH_REPORTS)

        assertEquals(
            listOf<ConsentSettingsAction>(ConsentSettingsAction.OnCrashReportsChanged(isAllowed = false)),
            actions,
        )
    }
}
