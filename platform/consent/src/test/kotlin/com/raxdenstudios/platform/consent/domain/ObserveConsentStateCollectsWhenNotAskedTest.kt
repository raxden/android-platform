package com.raxdenstudios.platform.consent.domain

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentMode
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.domain.model.DeviceCountry
import com.raxdenstudios.platform.consent.domain.model.SavedConsent
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** [ObserveConsentStateUseCaseImpl] over the real requirement of an app that collects when nobody is asked. */
internal class ObserveConsentStateCollectsWhenNotAskedTest {

    private val repository: ConsentRepository = mockk()

    private val useCase = ObserveConsentStateUseCaseImpl(
        repository = repository,
        resolveConsentRequirementUseCase = ResolveConsentRequirementUseCaseImpl(
            repository = repository,
            collectsWhenNotAsked = true,
        ),
    )

    private val denied = Consent.denied
    private val granted = Consent.granted

    private fun givenDevice(
        saved: SavedConsent?,
        policy: ConsentPolicy,
        launch: Int = 1,
    ) {
        every { repository.observeConsent() } returns MutableStateFlow(Answer.Success(saved))
        coEvery { repository.getPolicy() } returns Answer.Success(policy)
        coEvery { repository.getLaunchNumber() } returns Answer.Success(launch)
        coEvery { repository.getDeviceCountry() } returns
            Answer.Success(DeviceCountry("ES", DeviceCountry.Source.SIM))
    }

    private suspend fun observe(): Answer<ConsentState, Failure> {
        var state: Answer<ConsentState, Failure>? = null
        useCase(ObserveConsentStateUseCase.Params).test {
            state = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        return checkNotNull(state)
    }

    @Test
    fun `Given a saved no of the current version and OFF in the region When observed Then it stays denied`() = runTest {
        givenDevice(
            saved = SavedConsent(analytics = false, crashReports = false, version = 1),
            policy = ConsentPolicy(mode = ConsentMode.OFF, version = 1),
        )

        assertEquals(Answer.Success(ConsentState(denied, isPending = false)), observe())
    }

    @Test
    fun `Given a saved no of an older version and OFF in the region When observed Then it stays denied`() = runTest {
        givenDevice(
            saved = SavedConsent(analytics = false, crashReports = false, version = 1),
            policy = ConsentPolicy(mode = ConsentMode.OFF, version = 2),
        )

        assertEquals(Answer.Success(ConsentState(denied, isPending = false)), observe())
    }

    @Test
    fun `Given an older yes and OFF in the region When observed Then it is granted and not pending`() = runTest {
        givenDevice(
            saved = SavedConsent(analytics = true, crashReports = true, version = 1),
            policy = ConsentPolicy(mode = ConsentMode.OFF, version = 2),
        )

        assertEquals(Answer.Success(ConsentState(granted, isPending = false)), observe())
    }

    @Test
    fun `Given an older mixed answer and OFF in the region When observed Then only what it allowed is on`() = runTest {
        givenDevice(
            saved = SavedConsent(analytics = true, crashReports = false, version = 1),
            policy = ConsentPolicy(mode = ConsentMode.OFF, version = 2),
        )

        assertEquals(
            Answer.Success(ConsentState(Consent(analytics = true, crashReports = false), isPending = false)),
            observe(),
        )
    }

    @Test
    fun `Given REGION waiting for its launch and nobody answered When observed Then it is denied and not pending`() =
        runTest {
            givenDevice(
                saved = null,
                policy = ConsentPolicy(mode = ConsentMode.REGION, showOnLaunch = 3),
                launch = 1,
            )

            assertEquals(Answer.Success(ConsentState(denied, isPending = false)), observe())
        }

    @Test
    fun `Given REGION and the launch reached and nobody answered When observed Then it is denied and pending`() =
        runTest {
            givenDevice(
                saved = null,
                policy = ConsentPolicy(mode = ConsentMode.REGION, showOnLaunch = 3),
                launch = 3,
            )

            assertEquals(Answer.Success(ConsentState(denied, isPending = true)), observe())
        }

    @Test
    fun `Given OFF in the region and nobody answered When observed Then it is granted and not pending`() = runTest {
        givenDevice(saved = null, policy = ConsentPolicy(mode = ConsentMode.OFF))

        assertEquals(Answer.Success(ConsentState(granted, isPending = false)), observe())
    }
}
