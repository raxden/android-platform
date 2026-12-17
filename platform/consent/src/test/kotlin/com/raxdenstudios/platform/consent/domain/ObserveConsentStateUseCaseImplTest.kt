package com.raxdenstudios.platform.consent.domain

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentMode
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.domain.model.SavedConsent
import com.raxdenstudios.platform.consent.test.testFailure
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class ObserveConsentStateUseCaseImplTest {

    private val repository: ConsentRepository = mockk()
    private val resolveConsentRequirementUseCase: ResolveConsentRequirementUseCase = mockk()

    private val useCase = ObserveConsentStateUseCaseImpl(
        repository = repository,
        resolveConsentRequirementUseCase = resolveConsentRequirementUseCase,
    )

    private val denied = Consent.denied
    private val granted = Consent.granted

    init {
        coEvery { repository.getLaunchNumber() } returns Answer.Success(1)
    }

    private fun givenSaved(
        saved: SavedConsent?,
    ) {
        every { repository.observeConsent() } returns MutableStateFlow(Answer.Success(saved))
    }

    private fun givenPolicy(
        mode: ConsentMode,
        version: Int,
        showOnLaunch: Int = 1,
    ) {
        coEvery { repository.getPolicy() } returns
            Answer.Success(ConsentPolicy(mode = mode, version = version, showOnLaunch = showOnLaunch))
    }

    private fun givenLaunch(
        number: Int,
    ) {
        coEvery { repository.getLaunchNumber() } returns Answer.Success(number)
    }

    private fun givenRequirement(
        state: ConsentState,
    ) {
        coEvery { resolveConsentRequirementUseCase(any()) } returns Answer.Success(state)
    }

    private suspend fun observe(): Answer<ConsentState, Failure> {
        var state: Answer<ConsentState, Failure>? = null
        useCase(ObserveConsentStateUseCase.Params).test {
            state = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        return checkNotNull(state)
    }

    // A valid answer.

    @Test
    fun `Given a valid answer When observed Then it wins over every mode`() = runTest {
        givenRequirement(ConsentState(denied, isPending = true))
        val saved = SavedConsent(analytics = true, crashReports = false, version = 2)
        givenSaved(saved)

        ConsentMode.entries.forEach { mode ->
            givenPolicy(mode, version = 2)

            assertEquals(
                mode.name,
                Answer.Success(ConsentState(Consent(analytics = true, crashReports = false), isPending = false)),
                observe(),
            )
        }
        coVerify(exactly = 0) { resolveConsentRequirementUseCase(any()) }
    }

    @Test
    fun `Given an answer of a newer version than the policy When observed Then it is valid`() = runTest {
        givenSaved(SavedConsent(analytics = false, crashReports = true, version = 5))
        givenPolicy(ConsentMode.EVERYONE, version = 2)

        assertEquals(
            Answer.Success(ConsentState(Consent(analytics = false, crashReports = true), isPending = false)),
            observe(),
        )
    }

    @Test
    fun `Given an answer of RadioSquare without a version and the first policy When observed Then it is valid`() =
        runTest {
            givenSaved(SavedConsent(analytics = true, crashReports = true))
            givenPolicy(ConsentMode.REGION, version = 1)

            assertEquals(Answer.Success(ConsentState(granted, isPending = false)), observe())
        }

    @Test
    fun `Given the policy cannot be read When observed Then the first version is the policy`() = runTest {
        coEvery { repository.getPolicy() } returns Answer.Failure(testFailure)
        givenSaved(SavedConsent(analytics = true, crashReports = false, version = 1))

        assertEquals(
            Answer.Success(ConsentState(Consent(analytics = true, crashReports = false), isPending = false)),
            observe(),
        )
    }

    // An old answer.

    @Test
    fun `Given an older answer and REGION When observed Then it is denied and pending in the region`() = runTest {
        givenSaved(SavedConsent(analytics = true, crashReports = true, version = 1))
        givenPolicy(ConsentMode.REGION, version = 2)
        givenRequirement(ConsentState(denied, isPending = true))

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
    }

    @Test
    fun `Given an older answer and REGION When observed Then it is denied and pending outside the region too`() =
        runTest {
            givenSaved(SavedConsent(analytics = true, crashReports = true, version = 1))
            givenPolicy(ConsentMode.REGION, version = 2)
            givenRequirement(ConsentState(granted, isPending = false))

            assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
        }

    @Test
    fun `Given an older answer and EVERYONE When observed Then it is denied and pending in the region`() = runTest {
        givenSaved(SavedConsent(analytics = true, crashReports = true, version = 1))
        givenPolicy(ConsentMode.EVERYONE, version = 2)
        givenRequirement(ConsentState(denied, isPending = true))

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
    }

    @Test
    fun `Given an older answer and EVERYONE When observed Then it is denied and pending outside the region too`() =
        runTest {
            givenSaved(SavedConsent(analytics = true, crashReports = true, version = 1))
            givenPolicy(ConsentMode.EVERYONE, version = 2)
            givenRequirement(ConsentState(granted, isPending = false))

            assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
        }

    @Test
    fun `Given an older answer and OFF outside the region When observed Then it is not pending, all yes stays yes`() =
        runTest {
            givenSaved(SavedConsent(analytics = true, crashReports = true, version = 1))
            givenPolicy(ConsentMode.OFF, version = 2)
            givenRequirement(ConsentState(granted, isPending = false))

            assertEquals(Answer.Success(ConsentState(granted, isPending = false)), observe())
        }

    @Test
    fun `Given an older answer and OFF outside the region When observed Then all no stays no`() = runTest {
        givenSaved(SavedConsent(analytics = false, crashReports = false, version = 1))
        givenPolicy(ConsentMode.OFF, version = 2)
        givenRequirement(ConsentState(granted, isPending = false))

        assertEquals(Answer.Success(ConsentState(denied, isPending = false)), observe())
    }

    @Test
    fun `Given an older mixed answer and OFF outside the region When observed Then only what it allowed is on`() =
        runTest {
            givenPolicy(ConsentMode.OFF, version = 2)
            givenRequirement(ConsentState(granted, isPending = false))

            givenSaved(SavedConsent(analytics = true, crashReports = false, version = 1))
            assertEquals(
                Answer.Success(ConsentState(Consent(analytics = true, crashReports = false), isPending = false)),
                observe(),
            )

            givenSaved(SavedConsent(analytics = false, crashReports = true, version = 1))
            assertEquals(
                Answer.Success(ConsentState(Consent(analytics = false, crashReports = true), isPending = false)),
                observe(),
            )
        }

    @Test
    fun `Given an older all yes answer and OFF in the region When observed Then it is denied and not pending`() =
        runTest {
            givenSaved(SavedConsent(analytics = true, crashReports = true, version = 1))
            givenPolicy(ConsentMode.OFF, version = 2)
            givenRequirement(ConsentState(denied, isPending = false))

            assertEquals(Answer.Success(ConsentState(denied, isPending = false)), observe())
        }

    // No answer.

    @Test
    fun `Given no answer and a requirement When observed Then it is the state of the requirement`() = runTest {
        givenSaved(null)
        givenPolicy(ConsentMode.REGION, version = 1)

        givenRequirement(ConsentState(denied, isPending = true))
        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())

        givenRequirement(ConsentState(granted, isPending = false))
        assertEquals(Answer.Success(ConsentState(granted, isPending = false)), observe())
    }

    @Test
    fun `Given no answer and the requirement fails When observed Then the failure is passed on`() = runTest {
        givenSaved(null)
        givenPolicy(ConsentMode.REGION, version = 1)
        coEvery { resolveConsentRequirementUseCase(any()) } returns Answer.Failure(testFailure)

        assertEquals(Answer.Failure(testFailure), observe())
    }

    // The launch in which the question appears.

    @Test
    fun `Given the launch is before the one set and nobody answered When observed Then it is denied and not pending`() =
        runTest {
            givenSaved(null)
            givenPolicy(ConsentMode.REGION, version = 1, showOnLaunch = 3)
            givenLaunch(1)
            givenRequirement(ConsentState(denied, isPending = true))

            assertEquals(Answer.Success(ConsentState(denied, isPending = false)), observe())
        }

    @Test
    fun `Given the launch is the one set and nobody answered When observed Then the user is asked`() = runTest {
        givenSaved(null)
        givenPolicy(ConsentMode.REGION, version = 1, showOnLaunch = 3)
        givenLaunch(3)
        givenRequirement(ConsentState(denied, isPending = true))

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
    }

    @Test
    fun `Given the launch is after the one set and nobody answered When observed Then the user is asked`() = runTest {
        givenSaved(null)
        givenPolicy(ConsentMode.EVERYONE, version = 1, showOnLaunch = 3)
        givenLaunch(7)
        givenRequirement(ConsentState(denied, isPending = true))

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
    }

    @Test
    fun `Given the launch is before the one set and the answer is old When observed Then it is not pending`() =
        runTest {
            givenSaved(SavedConsent(analytics = true, crashReports = true, version = 1))
            givenPolicy(ConsentMode.REGION, version = 2, showOnLaunch = 3)
            givenLaunch(2)

            assertEquals(Answer.Success(ConsentState(denied, isPending = false)), observe())
        }

    @Test
    fun `Given the launch is before the one set and the answer is valid When observed Then the answer wins`() =
        runTest {
            givenSaved(SavedConsent(analytics = true, crashReports = false, version = 2))
            givenPolicy(ConsentMode.REGION, version = 2, showOnLaunch = 3)
            givenLaunch(1)

            assertEquals(
                Answer.Success(ConsentState(Consent(analytics = true, crashReports = false), isPending = false)),
                observe(),
            )
        }

    @Test
    fun `Given the launch is before the one set and nobody is asked outside the region When observed Then it is on`() =
        runTest {
            givenSaved(null)
            givenPolicy(ConsentMode.REGION, version = 1, showOnLaunch = 3)
            givenLaunch(1)
            givenRequirement(ConsentState(granted, isPending = false))

            assertEquals(Answer.Success(ConsentState(granted, isPending = false)), observe())
        }

    @Test
    fun `Given EVERYONE and N of 2 When the launch is 1, 2 and 3 Then only the first is not pending`() = runTest {
        givenSaved(null)
        givenPolicy(ConsentMode.EVERYONE, version = 1, showOnLaunch = 2)
        givenRequirement(ConsentState(denied, isPending = true))

        givenLaunch(1)
        assertEquals(Answer.Success(ConsentState(denied, isPending = false)), observe())
        givenLaunch(2)
        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
        givenLaunch(3)
        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
    }

    @Test
    fun `Given a version rise and N of 2 When the launch is 1, 2 and 3 Then only the first is not pending`() = runTest {
        givenSaved(SavedConsent(analytics = true, crashReports = true, version = 1))
        givenPolicy(ConsentMode.REGION, version = 2, showOnLaunch = 2)

        givenLaunch(1)
        assertEquals(Answer.Success(ConsentState(denied, isPending = false)), observe())
        givenLaunch(2)
        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
        givenLaunch(3)
        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
    }

    @Test
    fun `Given the launch number cannot be read When observed Then the user is asked now`() = runTest {
        givenSaved(null)
        givenPolicy(ConsentMode.REGION, version = 1, showOnLaunch = 3)
        coEvery { repository.getLaunchNumber() } returns Answer.Failure(testFailure)
        givenRequirement(ConsentState(denied, isPending = true))

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
    }

    @Test
    fun `Given the launch is not reached and the requirement fails When observed Then it fails`() = runTest {
        givenSaved(null)
        givenPolicy(ConsentMode.REGION, version = 1, showOnLaunch = 3)
        givenLaunch(1)
        coEvery { resolveConsentRequirementUseCase(any()) } returns Answer.Failure(testFailure)

        assertEquals(Answer.Failure(testFailure), observe())
    }

    // The flow.

    @Test
    fun `Given no answer When one is saved Then it emits again with the answer`() = runTest {
        val flow = MutableStateFlow<Answer<SavedConsent?, Failure>>(Answer.Success(null))
        every { repository.observeConsent() } returns flow
        givenPolicy(ConsentMode.REGION, version = 1)
        givenRequirement(ConsentState(denied, isPending = true))
        val saved = SavedConsent(analytics = true, crashReports = false, version = 1)

        useCase(ObserveConsentStateUseCase.Params).test {
            assertEquals(Answer.Success(ConsentState(denied, isPending = true)), awaitItem())

            flow.value = Answer.Success(saved)

            assertEquals(Answer.Success(ConsentState(saved.toConsent(), isPending = false)), awaitItem())
        }
    }

    @Test
    fun `Given the answer cannot be read When observed Then the failure is passed on`() = runTest {
        every { repository.observeConsent() } returns MutableStateFlow(Answer.Failure(testFailure))

        assertEquals(Answer.Failure(testFailure), observe())
        coVerify(exactly = 0) { resolveConsentRequirementUseCase(any()) }
    }
}
