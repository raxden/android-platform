package com.raxdenstudios.platform.whatsnew.ui.sheet

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewRelease
import com.raxdenstudios.platform.whatsnew.test.screenshot.SNAPSHOT_QUALIFIERS
import com.raxdenstudios.platform.whatsnew.test.screenshot.SNAPSHOT_SDK
import com.raxdenstudios.platform.whatsnew.test.screenshot.captureSnapshots
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SNAPSHOT_SDK], qualifiers = SNAPSHOT_QUALIFIERS)
internal class WhatsNewSheetShotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(
        name: String,
        release: WhatsNewRelease,
        locale: String? = null,
        fontScale: Float? = null,
    ) {
        composeRule.captureSnapshots(name = name, locale = locale) {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale ?: density.fontScale),
            ) {
                // The sheet's container color, as the real bottom sheet.
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    WhatsNewSheetContent(release = release, onClose = {})
                }
            }
        }
    }

    @Test
    fun `Given one item Then the sheet is captured in light and dark`() {
        capture(name = "whatsnew_one_item", release = WhatsNewSheetSamples.oneItem)
    }

    @Test
    fun `Given four items Then the sheet is captured in light and dark`() {
        capture(name = "whatsnew_four_items", release = WhatsNewSheetSamples.fourItems)
    }

    @Test
    fun `Given long German texts Then the sheet is captured in light and dark`() {
        capture(name = "whatsnew_four_items", release = WhatsNewSheetSamples.fourItems, locale = "de")
    }

    @Test
    fun `Given font scale 1_3 Then the sheet is captured in light and dark`() {
        capture(name = "whatsnew_four_items_large_font", release = WhatsNewSheetSamples.fourItems, fontScale = 1.3f)
    }
}
