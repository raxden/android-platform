package com.raxdenstudios.platform.whatsnew.ui.sheet

import android.view.KeyEvent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.raxdenstudios.platform.ui.theme.PreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class WhatsNewSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val closed = mutableListOf<WhatsNewCloseMethod>()

    private fun setContent() {
        composeRule.setContent {
            PreviewTheme {
                WhatsNewSheet(release = WhatsNewSheetSamples.oneItem, onClose = { method -> closed += method })
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `Given the sheet is shown When the button is clicked Then onClose is called once with BUTTON`() {
        setContent()

        composeRule.onNodeWithTag(WhatsNewTestTags.CLOSE).performClick()
        composeRule.mainClock.advanceTimeBy(HIDE_MS)
        composeRule.waitForIdle()

        assertEquals(listOf(WhatsNewCloseMethod.BUTTON), closed)
    }

    @Test
    fun `Given the sheet is shown When back is pressed Then onClose is called once with BACK`() {
        setContent()

        // The sheet lives in its own dialog window: back must go to that dialog, not to the activity.
        val dialog = ShadowDialog.getLatestDialog()
        dialog.window!!.decorView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
        dialog.window!!.decorView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        composeRule.mainClock.advanceTimeBy(HIDE_MS)
        composeRule.waitForIdle()

        assertEquals(listOf(WhatsNewCloseMethod.BACK), closed)
    }

    @Test
    fun `Given the sheet is shown When it is swiped down Then onClose is called once with SWIPE`() {
        setContent()

        composeRule.onNodeWithTag(WhatsNewTestTags.SHEET, useUnmergedTree = true)
            .performTouchInput { swipeDown() }
        composeRule.mainClock.advanceTimeBy(HIDE_MS)
        composeRule.waitForIdle()

        assertEquals(listOf(WhatsNewCloseMethod.SWIPE), closed)
    }

    private companion object {
        const val HIDE_MS = 1_000L
    }
}
