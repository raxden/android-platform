package com.raxdenstudios.platform.consent.ui.gate

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.rules.MainDispatcherRule
import com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCase
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.test.testFailure
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class ConsentGateViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(testDispatcher = testDispatcher)

    private val observeConsentStateUseCase: ObserveConsentStateUseCase = mockk()

    private fun createViewModel(
        flow: Flow<Answer<ConsentState, Failure>>,
    ): ConsentGateViewModel {
        every { observeConsentStateUseCase(any()) } returns flow
        return ConsentGateViewModel(observeConsentStateUseCase)
    }

    @Test
    fun `Given the state is not known yet When created Then the status is UNKNOWN`() = runTest {
        val viewModel = createViewModel(MutableSharedFlow())
        advanceUntilIdle()

        assertEquals(ConsentGateStatus.UNKNOWN, viewModel.status.value)
    }

    @Test
    fun `Given a pending state When observed Then the status is PENDING`() = runTest {
        val viewModel = createViewModel(MutableStateFlow(Answer.Success(ConsentState(Consent.denied, true))))
        advanceUntilIdle()

        assertEquals(ConsentGateStatus.PENDING, viewModel.status.value)
    }

    @Test
    fun `Given a state that is not pending When observed Then the status is OPEN`() = runTest {
        val viewModel = createViewModel(MutableStateFlow(Answer.Success(ConsentState(Consent.granted, false))))
        advanceUntilIdle()

        assertEquals(ConsentGateStatus.OPEN, viewModel.status.value)
    }

    @Test
    fun `Given the state cannot be read When observed Then the status is OPEN`() = runTest {
        val viewModel = createViewModel(MutableStateFlow(Answer.Failure(testFailure)))
        advanceUntilIdle()

        assertEquals(ConsentGateStatus.OPEN, viewModel.status.value)
    }

    @Test
    fun `Given a pending state When the user answers Then the status goes from PENDING to OPEN`() = runTest {
        val flow = MutableStateFlow<Answer<ConsentState, Failure>>(Answer.Success(ConsentState(Consent.denied, true)))
        val viewModel = createViewModel(flow)

        viewModel.status.test {
            assertEquals(ConsentGateStatus.UNKNOWN, awaitItem())
            assertEquals(ConsentGateStatus.PENDING, awaitItem())

            flow.value = Answer.Success(ConsentState(Consent.granted, false))

            assertEquals(ConsentGateStatus.OPEN, awaitItem())
        }
    }
}
