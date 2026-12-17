package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentMode
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.SavedConsent
import com.raxdenstudios.platform.consent.test.testFailure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class SaveConsentUseCaseImplTest {

    private val repository: ConsentRepository = mockk()

    private val useCase = SaveConsentUseCaseImpl(repository = repository)

    @Before
    fun setUp() {
        coEvery { repository.applyConsent(any()) } returns Answer.Success(Unit)
        coEvery { repository.resetAnalytics() } returns Answer.Success(Unit)
        coEvery { repository.getPolicy() } returns Answer.Success(ConsentPolicy())
        coEvery { repository.saveConsent(any()) } returns Answer.Success(Unit)
    }

    @Test
    fun `Given analytics allowed When invoked Then applies before saving and does not reset analytics`() = runTest {
        val consent = Consent.granted

        val result = useCase(SaveConsentUseCase.Params(consent))

        assertEquals(Answer.Success(Unit), result)
        coVerifyOrder {
            repository.applyConsent(consent)
            repository.saveConsent(SavedConsent(consent, version = 1))
        }
        coVerify(exactly = 0) { repository.resetAnalytics() }
    }

    @Test
    fun `Given analytics denied When invoked Then applies, resets analytics and saves in that order`() = runTest {
        val consent = Consent(analytics = false, crashReports = true)

        val result = useCase(SaveConsentUseCase.Params(consent))

        assertEquals(Answer.Success(Unit), result)
        coVerifyOrder {
            repository.applyConsent(consent)
            repository.resetAnalytics()
            repository.saveConsent(SavedConsent(consent, version = 1))
        }
    }

    @Test
    fun `Given only analytics allowed When invoked Then analytics is not reset`() = runTest {
        useCase(SaveConsentUseCase.Params(Consent(analytics = true, crashReports = false)))

        coVerify(exactly = 0) { repository.resetAnalytics() }
    }

    @Test
    fun `Given a policy of version 4 When invoked Then the answer is saved with that version`() = runTest {
        coEvery { repository.getPolicy() } returns Answer.Success(ConsentPolicy(ConsentMode.EVERYONE, version = 4))

        useCase(SaveConsentUseCase.Params(Consent.granted))

        coVerify(exactly = 1) { repository.saveConsent(SavedConsent(Consent.granted, version = 4)) }
    }

    @Test
    fun `Given the policy cannot be read When invoked Then the answer is saved with the first version`() = runTest {
        coEvery { repository.getPolicy() } returns Answer.Failure(testFailure)

        val result = useCase(SaveConsentUseCase.Params(Consent.denied))

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { repository.saveConsent(SavedConsent(Consent.denied, version = 1)) }
    }

    @Test
    fun `Given applying fails When invoked Then it still resets, saves and returns the save result`() = runTest {
        coEvery { repository.applyConsent(any()) } returns Answer.Failure(testFailure)
        val consent = Consent.denied

        val result = useCase(SaveConsentUseCase.Params(consent))

        assertEquals(Answer.Success(Unit), result)
        coVerifyOrder {
            repository.applyConsent(consent)
            repository.resetAnalytics()
            repository.saveConsent(SavedConsent(consent, version = 1))
        }
    }

    @Test
    fun `Given the reset fails When invoked Then it still saves and returns the save result`() = runTest {
        coEvery { repository.resetAnalytics() } returns Answer.Failure(testFailure)

        val result = useCase(SaveConsentUseCase.Params(Consent.denied))

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { repository.saveConsent(SavedConsent(Consent.denied, version = 1)) }
    }

    @Test
    fun `Given saving fails When invoked Then returns the failure`() = runTest {
        coEvery { repository.saveConsent(any()) } returns Answer.Failure(testFailure)

        val result = useCase(SaveConsentUseCase.Params(Consent.granted))

        assertEquals(Answer.Failure(testFailure), result)
    }
}
