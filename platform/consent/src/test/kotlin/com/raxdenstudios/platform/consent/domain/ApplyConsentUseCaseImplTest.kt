package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.test.testFailure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class ApplyConsentUseCaseImplTest {

    private val observeConsentStateUseCase: ObserveConsentStateUseCase = mockk()
    private val repository: ConsentRepository = mockk()

    private val useCase = ApplyConsentUseCaseImpl(
        observeConsentStateUseCase = observeConsentStateUseCase,
        repository = repository,
    )

    @Test
    fun `Given a state with a consent When invoked Then applies that consent`() = runTest {
        val consent = Consent(analytics = true, crashReports = false)
        every { observeConsentStateUseCase(any()) } returns
            flowOf(Answer.Success(ConsentState(consent = consent, isPending = false)))
        coEvery { repository.applyConsent(any()) } returns Answer.Success(Unit)

        val result = useCase(ApplyConsentUseCase.Params)

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { repository.applyConsent(consent) }
    }

    @Test
    fun `Given a pending state When invoked Then applies the denied consent`() = runTest {
        every { observeConsentStateUseCase(any()) } returns
            flowOf(Answer.Success(ConsentState(consent = Consent.denied, isPending = true)))
        coEvery { repository.applyConsent(any()) } returns Answer.Success(Unit)

        useCase(ApplyConsentUseCase.Params)

        coVerify(exactly = 1) { repository.applyConsent(Consent.denied) }
    }

    @Test
    fun `Given the state cannot be read When invoked Then applies denied and returns the failure`() = runTest {
        every { observeConsentStateUseCase(any()) } returns flowOf(Answer.Failure(testFailure))
        coEvery { repository.applyConsent(any()) } returns Answer.Success(Unit)

        val result = useCase(ApplyConsentUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 1) { repository.applyConsent(Consent.denied) }
        coVerify(exactly = 1) { repository.applyConsent(any()) }
    }

    @Test
    fun `Given applying fails When invoked Then returns the failure`() = runTest {
        every { observeConsentStateUseCase(any()) } returns
            flowOf(Answer.Success(ConsentState(consent = Consent.granted, isPending = false)))
        coEvery { repository.applyConsent(any()) } returns Answer.Failure(testFailure)

        assertEquals(Answer.Failure(testFailure), useCase(ApplyConsentUseCase.Params))
    }
}
