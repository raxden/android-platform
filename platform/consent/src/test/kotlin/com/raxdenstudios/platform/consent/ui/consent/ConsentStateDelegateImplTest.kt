package com.raxdenstudios.platform.consent.ui.consent

import org.junit.Assert.assertEquals
import org.junit.Test

internal class ConsentStateDelegateImplTest {

    private val delegate = ConsentStateDelegateImpl()

    @Test
    fun `Given delegate When created Then nothing is allowed and the single choice is shown`() {
        assertEquals(
            ConsentUIState(
                canChooseSeparately = false,
                isChoosingSeparately = false,
                isAnalyticsAllowed = false,
                isCrashReportsAllowed = false,
            ),
            delegate.uiState.value,
        )
    }

    @Test
    fun `Given delegate When showSeparateChoices Then only isChoosingSeparately changes`() {
        delegate.showSeparateChoices()

        assertEquals(ConsentUIState(isChoosingSeparately = true), delegate.uiState.value)
    }

    @Test
    fun `Given delegate When the options are updated Then the switches and the choose button follow them`() {
        delegate.updateOptions(canChooseSeparately = true, isAnalyticsAllowed = true, isCrashReportsAllowed = false)

        assertEquals(
            ConsentUIState(canChooseSeparately = true, isAnalyticsAllowed = true, isCrashReportsAllowed = false),
            delegate.uiState.value,
        )
    }

    @Test
    fun `Given the options updated When separate choices are shown Then the switches keep the options`() {
        delegate.updateOptions(canChooseSeparately = true, isAnalyticsAllowed = true, isCrashReportsAllowed = true)

        delegate.showSeparateChoices()

        assertEquals(
            ConsentUIState(
                canChooseSeparately = true,
                isChoosingSeparately = true,
                isAnalyticsAllowed = true,
                isCrashReportsAllowed = true,
            ),
            delegate.uiState.value,
        )
    }

    @Test
    fun `Given delegate When updateAnalyticsAllowed Then only the analytics switch changes`() {
        delegate.updateAnalyticsAllowed(isAllowed = true)

        assertEquals(ConsentUIState(isAnalyticsAllowed = true), delegate.uiState.value)
    }

    @Test
    fun `Given delegate When updateCrashReportsAllowed Then only the crash reports switch changes`() {
        delegate.updateCrashReportsAllowed(isAllowed = true)

        assertEquals(ConsentUIState(isCrashReportsAllowed = true), delegate.uiState.value)
    }

    @Test
    fun `Given a switch on When it is turned off Then it is off and the other one is kept`() {
        delegate.updateAnalyticsAllowed(isAllowed = true)
        delegate.updateCrashReportsAllowed(isAllowed = true)

        delegate.updateAnalyticsAllowed(isAllowed = false)

        assertEquals(ConsentUIState(isCrashReportsAllowed = true), delegate.uiState.value)
    }
}
