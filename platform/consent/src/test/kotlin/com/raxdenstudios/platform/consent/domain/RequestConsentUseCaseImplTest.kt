package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.test.testFailure
import com.raxdenstudios.platform.consent.ui.prompt.ConsentPrompt
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class RequestConsentUseCaseImplTest {

    private val observeConsentStateUseCase: ObserveConsentStateUseCase = mockk()
    private val prompt: ConsentPrompt = mockk()
    private var shownCount = 0
    private var cancelledCount = 0

    private val pending = Answer.Success(ConsentState(Consent.denied, isPending = true))
    private val answered = Answer.Success(ConsentState(Consent.granted, isPending = false))

    private fun TestScope.createUseCase() = RequestConsentUseCaseImpl(
        observeConsentStateUseCase = observeConsentStateUseCase,
        prompt = prompt,
        mainDispatcher = StandardTestDispatcher(testScheduler),
    )

    // A question that stays on screen until its caller is cancelled, like the real one.
    private fun showsUntilCancelled() {
        coEvery { prompt.show() } coAnswers {
            shownCount++
            try {
                awaitCancellation()
            } finally {
                cancelledCount++
            }
        }
    }

    @Test
    fun `Given nobody has to be asked When invoked Then returns success and never shows the question`() = runTest {
        every { observeConsentStateUseCase(any()) } returns flowOf(answered)

        val result = createUseCase()(RequestConsentUseCase.Params)

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 0) { prompt.show() }
    }

    @Test
    fun `Given the state cannot be read When invoked Then returns that failure and never shows the question`() =
        runTest {
            every { observeConsentStateUseCase(any()) } returns flowOf(Answer.Failure(testFailure))

            val result = createUseCase()(RequestConsentUseCase.Params)

            assertEquals(Answer.Failure(testFailure), result)
            coVerify(exactly = 0) { prompt.show() }
        }

    @Test
    fun `Given the user has to be asked When invoked Then it suspends while the question is shown`() = runTest {
        every { observeConsentStateUseCase(any()) } returns MutableStateFlow(pending)
        showsUntilCancelled()

        val result = async { createUseCase()(RequestConsentUseCase.Params) }
        runCurrent()

        assertFalse(result.isCompleted)
        assertEquals(1, shownCount)
        result.cancel()
    }

    @Test
    fun `Given the question is shown When the answer is saved Then returns success and takes the question away`() =
        runTest {
            val state = MutableStateFlow<Answer<ConsentState, Failure>>(pending)
            every { observeConsentStateUseCase(any()) } returns state
            showsUntilCancelled()
            val result = async { createUseCase()(RequestConsentUseCase.Params) }
            runCurrent()

            state.value = answered
            runCurrent()

            assertTrue(result.isCompleted)
            assertEquals(Answer.Success(Unit), result.await())
            assertEquals(1, cancelledCount)
        }

    @Test
    fun `Given the question is shown When the state can no longer be read Then returns that failure`() = runTest {
        val state = MutableStateFlow<Answer<ConsentState, Failure>>(pending)
        every { observeConsentStateUseCase(any()) } returns state
        showsUntilCancelled()
        val result = async { createUseCase()(RequestConsentUseCase.Params) }
        runCurrent()

        state.value = Answer.Failure(testFailure)
        runCurrent()

        assertEquals(Answer.Failure(testFailure), result.await())
        assertEquals(1, cancelledCount)
    }

    @Test
    fun `Given the question cannot be shown When invoked Then returns that failure`() = runTest {
        every { observeConsentStateUseCase(any()) } returns MutableStateFlow(pending)
        coEvery { prompt.show() } returns Answer.Failure(testFailure)

        val result = createUseCase()(RequestConsentUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
    }

    @Test
    fun `Given two calls at the same time When the user answers Then one question is shown and both return`() =
        runTest {
            val state = MutableStateFlow<Answer<ConsentState, Failure>>(pending)
            every { observeConsentStateUseCase(any()) } returns state
            showsUntilCancelled()
            val useCase = createUseCase()
            val first = async { useCase(RequestConsentUseCase.Params) }
            val second = async { useCase(RequestConsentUseCase.Params) }
            runCurrent()

            state.value = answered
            runCurrent()

            assertEquals(Answer.Success(Unit), first.await())
            assertEquals(Answer.Success(Unit), second.await())
            assertEquals(1, shownCount)
        }

    @Test
    fun `Given the caller is cancelled while asking When invoked again Then the question is shown again`() = runTest {
        every { observeConsentStateUseCase(any()) } returns MutableStateFlow(pending)
        showsUntilCancelled()
        val useCase = createUseCase()
        val first = launch { useCase(RequestConsentUseCase.Params) }
        runCurrent()

        first.cancel()
        runCurrent()
        val second = async { useCase(RequestConsentUseCase.Params) }
        runCurrent()

        assertEquals(1, cancelledCount)
        assertEquals(2, shownCount)
        assertFalse(second.isCompleted)
        second.cancel()
    }

    @Test
    fun `Given a question that stays When the state was answered before Then a late call returns at once`() = runTest {
        val state = MutableStateFlow<Answer<ConsentState, Failure>>(pending)
        every { observeConsentStateUseCase(any()) } returns state
        showsUntilCancelled()
        val useCase = createUseCase()
        val first = async { useCase(RequestConsentUseCase.Params) }
        runCurrent()
        state.value = answered
        runCurrent()
        first.await()

        val late = useCase(RequestConsentUseCase.Params)

        assertEquals(Answer.Success(Unit), late)
        assertEquals(1, shownCount)
    }
}
