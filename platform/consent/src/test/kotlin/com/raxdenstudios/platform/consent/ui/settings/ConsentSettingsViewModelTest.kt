package com.raxdenstudios.platform.consent.ui.settings

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.rules.MainDispatcherRule
import com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCase
import com.raxdenstudios.platform.consent.domain.SaveConsentUseCase
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.test.testFailure
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class ConsentSettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(testDispatcher = testDispatcher)

    private val state = MutableStateFlow<Answer<ConsentState, Failure>>(
        Answer.Success(ConsentState(Consent.denied, isPending = false)),
    )

    private val observeConsentStateUseCase: ObserveConsentStateUseCase = mockk()

    /** Like the real one: it takes time and, once it ends, the observed state shows the saved consent. */
    private val saveConsentUseCase = FakeSaveConsentUseCase(state)

    private fun createViewModel(): ConsentSettingsViewModel {
        every { observeConsentStateUseCase(any()) } returns state
        return ConsentSettingsViewModel(
            observeConsentStateUseCase = observeConsentStateUseCase,
            saveConsentUseCase = saveConsentUseCase,
            stateDelegate = ConsentSettingsStateDelegateImpl(),
        )
    }

    private fun known(
        analytics: Boolean,
        crashReports: Boolean,
    ) = ConsentSwitches.Known(isAnalyticsAllowed = analytics, isCrashReportsAllowed = crashReports)

    @Test
    fun `Given a consent When created Then the switches show it`() = runTest {
        state.value = Answer.Success(ConsentState(Consent(analytics = true, crashReports = false), false))
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(known(analytics = true, crashReports = false), viewModel.uiState.value.switches)
    }

    @Test
    fun `Given the view model When created Then the switches are unknown until the consent arrives`() = runTest {
        val viewModel = createViewModel()

        assertEquals(ConsentSwitches.Unknown, viewModel.uiState.value.switches)
    }

    @Test
    fun `Given the consent cannot be read When created Then the switches are hidden`() = runTest {
        state.value = Answer.Failure(testFailure)
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(ConsentSwitches.Unknown, viewModel.uiState.value.switches)
    }

    @Test
    fun `Given known switches When the consent turns unreadable Then the switches are hidden`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        state.value = Answer.Failure(testFailure)
        advanceUntilIdle()

        assertEquals(ConsentSwitches.Unknown, viewModel.uiState.value.switches)
    }

    @Test
    fun `Given the consent cannot be read When a switch changes Then nothing is saved`() = runTest {
        state.value = Answer.Failure(testFailure)
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(ConsentSettingsAction.OnAnalyticsChanged(isAllowed = true))
        advanceUntilIdle()

        assertEquals(emptyList<Consent>(), saveConsentUseCase.saved)
    }

    @Test
    fun `Given analytics off When it is turned on Then it saves it and keeps the crash reports`() = runTest {
        state.value = Answer.Success(ConsentState(Consent(analytics = false, crashReports = true), false))
        val viewModel = createViewModel()

        viewModel.onAction(ConsentSettingsAction.OnAnalyticsChanged(isAllowed = true))
        advanceUntilIdle()

        assertEquals(listOf(Consent.granted), saveConsentUseCase.saved)
        assertEquals(known(analytics = true, crashReports = true), viewModel.uiState.value.switches)
    }

    @Test
    fun `Given crash reports on When they are turned off Then it saves it and keeps analytics`() = runTest {
        state.value = Answer.Success(ConsentState(Consent.granted, false))
        val viewModel = createViewModel()

        viewModel.onAction(ConsentSettingsAction.OnCrashReportsChanged(isAllowed = false))
        advanceUntilIdle()

        assertEquals(listOf(Consent(analytics = true, crashReports = false)), saveConsentUseCase.saved)
    }

    @Test
    fun `Given two switch changes in a row When both are processed Then both are kept`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(ConsentSettingsAction.OnAnalyticsChanged(isAllowed = true))
        viewModel.onAction(ConsentSettingsAction.OnCrashReportsChanged(isAllowed = true))
        advanceUntilIdle()

        assertEquals(
            listOf(Consent(analytics = true, crashReports = false), Consent.granted),
            saveConsentUseCase.saved,
        )
        assertEquals(known(analytics = true, crashReports = true), viewModel.uiState.value.switches)
    }

    @Test
    fun `Given a save that fails When a switch changes Then nothing throws and the next one is saved`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        saveConsentUseCase.result = Answer.Failure(testFailure)

        viewModel.onAction(ConsentSettingsAction.OnAnalyticsChanged(isAllowed = true))
        advanceUntilIdle()
        saveConsentUseCase.result = Answer.Success(Unit)
        viewModel.onAction(ConsentSettingsAction.OnCrashReportsChanged(isAllowed = true))
        advanceUntilIdle()

        assertEquals(
            listOf(Consent(analytics = true, crashReports = false), Consent(analytics = false, crashReports = true)),
            saveConsentUseCase.saved,
        )
    }

    private class FakeSaveConsentUseCase(
        private val state: MutableStateFlow<Answer<ConsentState, Failure>>,
    ) : SaveConsentUseCase {

        val saved = mutableListOf<Consent>()
        var result: Answer<Unit, Failure> = Answer.Success(Unit)

        override suspend fun invoke(
            params: SaveConsentUseCase.Params,
        ): Answer<Unit, Failure> {
            saved += params.consent
            delay(SAVE_DELAY_MS)
            if (result is Answer.Success) state.value = Answer.Success(ConsentState(params.consent, false))
            return result
        }
    }

    private companion object {
        const val SAVE_DELAY_MS = 100L
    }
}
