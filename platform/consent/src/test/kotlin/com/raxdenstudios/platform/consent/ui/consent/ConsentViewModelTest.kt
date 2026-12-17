package com.raxdenstudios.platform.consent.ui.consent

import app.cash.turbine.test
import com.raxdenstudios.commons.android.provider.StringProvider
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.rules.MainDispatcherRule
import com.raxdenstudios.platform.consent.R
import com.raxdenstudios.platform.consent.domain.GetConsentOptionsUseCase
import com.raxdenstudios.platform.consent.domain.SaveConsentUseCase
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentOptions
import com.raxdenstudios.platform.consent.test.testFailure
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.ui.EventDelegateImpl
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class ConsentViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(testDispatcher = testDispatcher)

    private val getConsentOptionsUseCase: GetConsentOptionsUseCase = mockk()
    private val saveConsentUseCase: SaveConsentUseCase = mockk()
    private val stringProvider: StringProvider = mockk()
    private val tracker: ConsentTracker = mockk(relaxed = true)

    private val allOn = ConsentUIState(
        canChooseSeparately = true,
        isAnalyticsAllowed = true,
        isCrashReportsAllowed = true,
    )

    @Before
    fun setUp() {
        coEvery { getConsentOptionsUseCase(any()) } returns Answer.Success(ConsentOptions())
        coEvery { saveConsentUseCase(any()) } returns Answer.Success(Unit)
        every { stringProvider.getString(R.string.consent_open_link_error) } returns "No app to open the link"
    }

    private fun TestScope.createViewModel(): ConsentViewModel {
        val viewModel = ConsentViewModel(
            privacyPolicyUrl = PRIVACY_POLICY_URL,
            getConsentOptionsUseCase = getConsentOptionsUseCase,
            saveConsentUseCase = saveConsentUseCase,
            stringProvider = stringProvider,
            tracker = tracker,
            stateDelegate = ConsentStateDelegateImpl(),
            eventDelegate = EventDelegateImpl(),
        )
        advanceUntilIdle()
        return viewModel
    }

    // The options.

    @Test
    fun `Given the options are not loaded yet When created Then nothing is offered`() {
        val viewModel = ConsentViewModel(
            privacyPolicyUrl = PRIVACY_POLICY_URL,
            getConsentOptionsUseCase = getConsentOptionsUseCase,
            saveConsentUseCase = saveConsentUseCase,
            stringProvider = stringProvider,
            tracker = tracker,
            stateDelegate = ConsentStateDelegateImpl(),
            eventDelegate = EventDelegateImpl(),
        )

        assertEquals(ConsentUIState(), viewModel.uiState.value)
    }

    @Test
    fun `Given the default options When created Then the choose button is offered and the switches start on`() =
        runTest {
            val viewModel = createViewModel()

            assertEquals(allOn, viewModel.uiState.value)
        }

    @Test
    fun `Given the choose separately option off When created Then it is not offered`() = runTest {
        coEvery { getConsentOptionsUseCase(any()) } returns
            Answer.Success(ConsentOptions(canChooseSeparately = false))

        val viewModel = createViewModel()

        assertEquals(allOn.copy(canChooseSeparately = false), viewModel.uiState.value)
    }

    @Test
    fun `Given mixed switch options When created Then each switch starts as the option says`() = runTest {
        coEvery { getConsentOptionsUseCase(any()) } returns
            Answer.Success(ConsentOptions(isAnalyticsOn = false, isCrashReportsOn = true))

        val viewModel = createViewModel()

        assertEquals(allOn.copy(isAnalyticsAllowed = false), viewModel.uiState.value)
    }

    @Test
    fun `Given the options cannot be read When created Then the default options are used`() = runTest {
        coEvery { getConsentOptionsUseCase(any()) } returns Answer.Failure(testFailure)

        val viewModel = createViewModel()

        assertEquals(allOn, viewModel.uiState.value)
    }

    // The answers.

    @Test
    fun `Given accept clicked When action is processed Then saves granted and tracks both allowed`() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(ConsentAction.OnAcceptClicked)
        advanceUntilIdle()

        coVerify(exactly = 1) { saveConsentUseCase(SaveConsentUseCase.Params(Consent.granted)) }
        verify(exactly = 1) { tracker.answered(isAnalyticsAllowed = true, isCrashReportsAllowed = true) }
    }

    @Test
    fun `Given reject clicked When action is processed Then saves denied and tracks both denied`() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(ConsentAction.OnRejectClicked)
        advanceUntilIdle()

        coVerify(exactly = 1) { saveConsentUseCase(SaveConsentUseCase.Params(Consent.denied)) }
        verify(exactly = 1) { tracker.answered(isAnalyticsAllowed = false, isCrashReportsAllowed = false) }
    }

    @Test
    fun `Given the save has not finished When accept clicked Then the event is tracked only once it ends`() = runTest {
        val release = CompletableDeferred<Answer<Unit, Failure>>()
        coEvery { saveConsentUseCase(any()) } coAnswers { release.await() }
        val viewModel = createViewModel()

        viewModel.onAction(ConsentAction.OnAcceptClicked)
        advanceUntilIdle()

        coVerify(exactly = 1) { saveConsentUseCase(any()) }
        verify(exactly = 0) { tracker.answered(any(), any()) }

        release.complete(Answer.Success(Unit))
        advanceUntilIdle()

        verify(exactly = 1) { tracker.answered(isAnalyticsAllowed = true, isCrashReportsAllowed = true) }
    }

    @Test
    fun `Given the save fails When accept clicked Then no event is tracked`() = runTest {
        coEvery { saveConsentUseCase(any()) } returns Answer.Failure(testFailure)
        val viewModel = createViewModel()

        viewModel.onAction(ConsentAction.OnAcceptClicked)
        advanceUntilIdle()

        coVerify(exactly = 1) { saveConsentUseCase(any()) }
        verify(exactly = 0) { tracker.answered(any(), any()) }
    }

    // Double tap.

    @Test
    fun `Given a double tap on accept When processed Then it saves and tracks once`() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(ConsentAction.OnAcceptClicked)
        viewModel.onAction(ConsentAction.OnAcceptClicked)
        advanceUntilIdle()

        coVerify(exactly = 1) { saveConsentUseCase(any()) }
        verify(exactly = 1) { tracker.answered(any(), any()) }
    }

    @Test
    fun `Given accept and then reject quickly When processed Then only the first answer counts`() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(ConsentAction.OnAcceptClicked)
        viewModel.onAction(ConsentAction.OnRejectClicked)
        advanceUntilIdle()

        coVerify(exactly = 1) { saveConsentUseCase(SaveConsentUseCase.Params(Consent.granted)) }
        coVerify(exactly = 0) { saveConsentUseCase(SaveConsentUseCase.Params(Consent.denied)) }
        verify(exactly = 1) { tracker.answered(isAnalyticsAllowed = true, isCrashReportsAllowed = true) }
    }

    @Test
    fun `Given an answer saved When the user taps again later Then it is ignored`() = runTest {
        val viewModel = createViewModel()
        viewModel.onAction(ConsentAction.OnAcceptClicked)
        advanceUntilIdle()

        viewModel.onAction(ConsentAction.OnRejectClicked)
        advanceUntilIdle()

        coVerify(exactly = 1) { saveConsentUseCase(any()) }
    }

    @Test
    fun `Given a failed save When the user taps again Then the second answer is saved and tracked`() = runTest {
        coEvery { saveConsentUseCase(any()) } returnsMany
            listOf(Answer.Failure(testFailure), Answer.Success(Unit))
        val viewModel = createViewModel()

        viewModel.onAction(ConsentAction.OnAcceptClicked)
        advanceUntilIdle()
        verify(exactly = 0) { tracker.answered(any(), any()) }

        viewModel.onAction(ConsentAction.OnRejectClicked)
        advanceUntilIdle()

        coVerify(exactly = 2) { saveConsentUseCase(any()) }
        coVerify(exactly = 1) { saveConsentUseCase(SaveConsentUseCase.Params(Consent.denied)) }
        verify(exactly = 1) { tracker.answered(isAnalyticsAllowed = false, isCrashReportsAllowed = false) }
    }

    @Test
    fun `Given the save throws When the user taps again Then the second answer is saved and tracked`() = runTest {
        coEvery { saveConsentUseCase(any()) } throws IllegalStateException("boom") andThen Answer.Success(Unit)
        val viewModel = createViewModel()

        viewModel.onAction(ConsentAction.OnAcceptClicked)
        advanceUntilIdle()
        verify(exactly = 0) { tracker.answered(any(), any()) }

        viewModel.onAction(ConsentAction.OnRejectClicked)
        advanceUntilIdle()

        coVerify(exactly = 2) { saveConsentUseCase(any()) }
        verify(exactly = 1) { tracker.answered(isAnalyticsAllowed = false, isCrashReportsAllowed = false) }
    }

    // Choose separately.

    @Test
    fun `Given choose separately clicked When action is processed Then the switches are shown as the options say`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.onAction(ConsentAction.OnChooseSeparatelyClicked)
            advanceUntilIdle()

            assertEquals(allOn.copy(isChoosingSeparately = true), viewModel.uiState.value)
        }

    @Test
    fun `Given choose separately clicked When nothing else happens Then nothing is saved or tracked`() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(ConsentAction.OnChooseSeparatelyClicked)
        advanceUntilIdle()

        coVerify(exactly = 0) { saveConsentUseCase(any()) }
        verify(exactly = 0) { tracker.answered(any(), any()) }
    }

    @Test
    fun `Given the separate choices When save is clicked without touching them Then it saves the options`() = runTest {
        coEvery { getConsentOptionsUseCase(any()) } returns
            Answer.Success(ConsentOptions(isAnalyticsOn = true, isCrashReportsOn = false))
        val viewModel = createViewModel()
        viewModel.onAction(ConsentAction.OnChooseSeparatelyClicked)

        viewModel.onAction(ConsentAction.OnSaveClicked)
        advanceUntilIdle()

        val consent = Consent(analytics = true, crashReports = false)
        coVerify(exactly = 1) { saveConsentUseCase(SaveConsentUseCase.Params(consent)) }
        verify(exactly = 1) { tracker.answered(isAnalyticsAllowed = true, isCrashReportsAllowed = false) }
    }

    @Test
    fun `Given the separate choices When one switch is turned off and saved Then the other is kept`() = runTest {
        val viewModel = createViewModel()
        viewModel.onAction(ConsentAction.OnChooseSeparatelyClicked)

        viewModel.onAction(ConsentAction.OnAnalyticsChanged(isAllowed = false))
        viewModel.onAction(ConsentAction.OnSaveClicked)
        advanceUntilIdle()

        val consent = Consent(analytics = false, crashReports = true)
        coVerify(exactly = 1) { saveConsentUseCase(SaveConsentUseCase.Params(consent)) }
        verify(exactly = 1) { tracker.answered(isAnalyticsAllowed = false, isCrashReportsAllowed = true) }
    }

    @Test
    fun `Given the separate choices When the crash reports switch is turned off Then only it changes`() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(ConsentAction.OnCrashReportsChanged(isAllowed = false))
        advanceUntilIdle()

        assertEquals(allOn.copy(isCrashReportsAllowed = false), viewModel.uiState.value)
    }

    @Test
    fun `Given analytics turned off When it is turned on again Then only it changes`() = runTest {
        val viewModel = createViewModel()
        viewModel.onAction(ConsentAction.OnAnalyticsChanged(isAllowed = false))

        viewModel.onAction(ConsentAction.OnAnalyticsChanged(isAllowed = true))
        advanceUntilIdle()

        assertEquals(allOn, viewModel.uiState.value)
    }

    @Test
    fun `Given the separate choices When reject is clicked Then it still saves denied`() = runTest {
        val viewModel = createViewModel()
        viewModel.onAction(ConsentAction.OnChooseSeparatelyClicked)
        advanceUntilIdle()

        viewModel.onAction(ConsentAction.OnRejectClicked)
        advanceUntilIdle()

        coVerify(exactly = 1) { saveConsentUseCase(SaveConsentUseCase.Params(Consent.denied)) }
    }

    @Test
    fun `Given privacy policy clicked When action is processed Then emits NavigateToUrl with the given URL`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.viewEvent.test {
                viewModel.onAction(ConsentAction.OnPrivacyPolicyClicked)
                advanceUntilIdle()

                assertEquals(
                    ConsentUIEvent.NavigateToUrl(url = PRIVACY_POLICY_URL, errorMessage = "No app to open the link"),
                    awaitItem(),
                )
            }
        }

    private companion object {
        const val PRIVACY_POLICY_URL = "https://example.com/privacy"
    }
}
