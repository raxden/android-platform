package com.raxdenstudios.platform.consent.ui.settings

import androidx.compose.ui.test.junit4.createComposeRule
import com.raxdenstudios.platform.consent.test.screenshot.SNAPSHOT_QUALIFIERS
import com.raxdenstudios.platform.consent.test.screenshot.SNAPSHOT_SDK
import com.raxdenstudios.platform.consent.test.screenshot.captureSnapshots
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SNAPSHOT_SDK], qualifiers = SNAPSHOT_QUALIFIERS)
internal class ConsentSettingsShotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `Given Spanish and known switches Then the privacy section is captured in light and dark`() {
        composeRule.captureSnapshots(name = "consent_settings", locale = "es") {
            ConsentSettingsContent(
                uiState = ConsentSettingsUIState(
                    switches = ConsentSwitches.Known(isAnalyticsAllowed = true, isCrashReportsAllowed = false),
                ),
            )
        }
    }
}
