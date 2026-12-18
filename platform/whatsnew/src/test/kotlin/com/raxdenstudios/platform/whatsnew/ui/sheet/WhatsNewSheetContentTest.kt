package com.raxdenstudios.platform.whatsnew.ui.sheet

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.raxdenstudios.platform.ui.theme.PreviewTheme
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewRelease
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class WhatsNewSheetContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val closed = mutableListOf<WhatsNewCloseMethod>()

    private fun setContent(
        release: WhatsNewRelease,
    ) {
        composeRule.setContent {
            PreviewTheme {
                WhatsNewSheetContent(release = release, onClose = { method -> closed += method })
            }
        }
    }

    @Test
    fun `Given a release When the close button is clicked Then onClose is called once with BUTTON`() {
        setContent(WhatsNewSheetSamples.fourItems)

        composeRule.onNodeWithTag(WhatsNewTestTags.CLOSE).performClick()

        assertEquals(listOf(WhatsNewCloseMethod.BUTTON), closed)
    }

    @Test
    fun `Given a release with four items When composed Then four item rows are drawn`() {
        setContent(WhatsNewSheetSamples.fourItems)

        composeRule.onAllNodesWithTag(WhatsNewTestTags.ITEM).assertCountEquals(4)
    }

    @Test
    fun `Given a release with one item When composed Then one item row is drawn`() {
        setContent(WhatsNewSheetSamples.oneItem)

        composeRule.onAllNodesWithTag(WhatsNewTestTags.ITEM).assertCountEquals(1)
    }

    @Test
    fun `Given the version 1_16_0 When composed Then the subtitle shows major and minor only`() {
        setContent(WhatsNewSheetSamples.oneItem)

        composeRule.onNode(hasText("Version 1.16")).assertExists()
    }
}
