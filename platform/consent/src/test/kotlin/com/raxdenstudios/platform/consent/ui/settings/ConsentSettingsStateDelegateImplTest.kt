package com.raxdenstudios.platform.consent.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

internal class ConsentSettingsStateDelegateImplTest {

    private val delegate = ConsentSettingsStateDelegateImpl()

    @Test
    fun `Given delegate When created Then the switches are unknown`() {
        assertEquals(ConsentSwitches.Unknown, delegate.uiState.value.switches)
    }

    @Test
    fun `Given delegate When the switches are updated Then they are in the state`() {
        val switches = ConsentSwitches.Known(isAnalyticsAllowed = true, isCrashReportsAllowed = false)

        delegate.updateSwitches(switches)

        assertEquals(ConsentSettingsUIState(switches), delegate.uiState.value)
    }
}
