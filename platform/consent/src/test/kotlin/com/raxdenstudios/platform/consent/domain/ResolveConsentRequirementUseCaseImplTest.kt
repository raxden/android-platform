package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentMode
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.domain.model.DeviceCountry
import com.raxdenstudios.platform.consent.test.testFailure
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class ResolveConsentRequirementUseCaseImplTest {

    private val repository: ConsentRepository = mockk()

    private val useCase = ResolveConsentRequirementUseCaseImpl(repository = repository, collectsWhenNotAsked = false)

    private val collectingUseCase = ResolveConsentRequirementUseCaseImpl(repository, collectsWhenNotAsked = true)

    private val regionCountryCodes = listOf("ES", "DE", "GB", "CH", "NO", "RE")
    private val outsideCountryCodes = listOf("US", "AR", "JP")

    private val denied = Consent.denied
    private val granted = Consent.granted

    @Before
    fun setUp() {
        givenPolicy(ConsentPolicy(mode = ConsentMode.REGION))
        givenTimeZoneCountry("US")
    }

    private fun givenPolicy(
        policy: ConsentPolicy,
    ) {
        coEvery { repository.getPolicy() } returns Answer.Success(policy)
    }

    private fun givenCountry(
        countryCode: String,
        source: DeviceCountry.Source,
    ) {
        coEvery { repository.getDeviceCountry() } returns Answer.Success(DeviceCountry(countryCode, source))
    }

    private fun givenTimeZoneCountry(
        countryCode: String,
    ) {
        coEvery { repository.getTimeZoneCountryCode() } returns Answer.Success(countryCode)
    }

    private suspend fun resolve(): Answer<ConsentState, Failure> = useCase(ResolveConsentRequirementUseCase.Params)

    private suspend fun resolveIn(
        mode: ConsentMode,
        countryCode: String,
    ): Answer<ConsentState, Failure> {
        givenPolicy(ConsentPolicy(mode = mode))
        givenCountry(countryCode, DeviceCountry.Source.NETWORK)
        return resolve()
    }

    // The whole table of the use case: 3 modes, in the region and outside.

    @Test
    fun `Given REGION and a country in the region When resolved Then it is denied and pending`() = runTest {
        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), resolveIn(ConsentMode.REGION, "ES"))
    }

    @Test
    fun `Given REGION and a country outside When resolved Then it is granted and not pending`() = runTest {
        assertEquals(Answer.Success(ConsentState(granted, isPending = false)), resolveIn(ConsentMode.REGION, "US"))
    }

    @Test
    fun `Given EVERYONE and a country in the region When resolved Then it is denied and pending`() = runTest {
        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), resolveIn(ConsentMode.EVERYONE, "ES"))
    }

    @Test
    fun `Given EVERYONE and a country outside When resolved Then it is denied and pending`() = runTest {
        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), resolveIn(ConsentMode.EVERYONE, "US"))
    }

    @Test
    fun `Given OFF and a country in the region When resolved Then it is denied and not pending`() = runTest {
        assertEquals(Answer.Success(ConsentState(denied, isPending = false)), resolveIn(ConsentMode.OFF, "ES"))
    }

    @Test
    fun `Given OFF and a country outside When resolved Then it is granted and not pending`() = runTest {
        assertEquals(Answer.Success(ConsentState(granted, isPending = false)), resolveIn(ConsentMode.OFF, "US"))
    }

    @Test
    fun `Given every mode and every country of the tests When resolved Then the table holds`() = runTest {
        ConsentMode.entries.forEach { mode ->
            regionCountryCodes.forEach { countryCode ->
                val expected = ConsentState(denied, isPending = mode != ConsentMode.OFF)
                assertEquals("$mode $countryCode", Answer.Success(expected), resolveIn(mode, countryCode))
            }
            outsideCountryCodes.forEach { countryCode ->
                val expected = when (mode) {
                    ConsentMode.REGION -> ConsentState(granted, isPending = false)
                    ConsentMode.EVERYONE -> ConsentState(denied, isPending = true)
                    ConsentMode.OFF -> ConsentState(granted, isPending = false)
                }
                assertEquals("$mode $countryCode", Answer.Success(expected), resolveIn(mode, countryCode))
            }
        }
    }

    @Test
    fun `Given the SIM country When resolved Then it decides like the network one`() = runTest {
        regionCountryCodes.forEach { countryCode ->
            givenCountry(countryCode, DeviceCountry.Source.SIM)

            assertEquals(countryCode, Answer.Success(ConsentState(denied, isPending = true)), resolve())
        }
        outsideCountryCodes.forEach { countryCode ->
            givenCountry(countryCode, DeviceCountry.Source.SIM)

            assertEquals(countryCode, Answer.Success(ConsentState(granted, isPending = false)), resolve())
        }
    }

    @Test
    fun `Given network or SIM country When resolved Then the time zone is not asked`() = runTest {
        givenCountry("ES", DeviceCountry.Source.NETWORK)
        resolve()
        givenCountry("US", DeviceCountry.Source.SIM)
        resolve()

        coVerify(exactly = 0) { repository.getTimeZoneCountryCode() }
    }

    // Extra countries of the policy.

    @Test
    fun `Given a SIM of Brazil and BR as an extra country When resolved Then it is denied and pending`() = runTest {
        givenPolicy(ConsentPolicy(mode = ConsentMode.REGION, extraCountries = setOf("BR")))
        givenCountry("BR", DeviceCountry.Source.SIM)

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), resolve())
    }

    @Test
    fun `Given a SIM of Brazil and no extra country When resolved Then it is granted and not pending`() = runTest {
        givenCountry("BR", DeviceCountry.Source.SIM)

        assertEquals(Answer.Success(ConsentState(granted, isPending = false)), resolve())
    }

    @Test
    fun `Given a SIM of Brazil, BR as an extra country and OFF When resolved Then it is denied and not pending`() =
        runTest {
            givenPolicy(ConsentPolicy(mode = ConsentMode.OFF, extraCountries = setOf("BR")))
            givenCountry("BR", DeviceCountry.Source.SIM)

            assertEquals(Answer.Success(ConsentState(denied, isPending = false)), resolve())
        }

    @Test
    fun `Given extra countries and a SIM of Spain When resolved Then Spain is still in the region`() = runTest {
        givenPolicy(ConsentPolicy(mode = ConsentMode.REGION, extraCountries = setOf("BR", "CA")))
        givenCountry("ES", DeviceCountry.Source.SIM)

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), resolve())
    }

    // Country not known.

    @Test
    fun `Given an unknown country and REGION When resolved Then it counts as in the region`() = runTest {
        givenCountry(DeviceCountry.FALLBACK_COUNTRY_CODE, DeviceCountry.Source.FALLBACK)

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), resolve())
    }

    @Test
    fun `Given an unknown country and EVERYONE When resolved Then it is denied and pending`() = runTest {
        givenPolicy(ConsentPolicy(mode = ConsentMode.EVERYONE))
        givenCountry(DeviceCountry.FALLBACK_COUNTRY_CODE, DeviceCountry.Source.FALLBACK)

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), resolve())
    }

    @Test
    fun `Given an unknown country and OFF When resolved Then it is denied and not pending`() = runTest {
        givenPolicy(ConsentPolicy(mode = ConsentMode.OFF))
        givenCountry(DeviceCountry.FALLBACK_COUNTRY_CODE, DeviceCountry.Source.FALLBACK)

        assertEquals(Answer.Success(ConsentState(denied, isPending = false)), resolve())
    }

    @Test
    fun `Given the country cannot be read When resolved Then it counts as in the region in every mode`() = runTest {
        coEvery { repository.getDeviceCountry() } returns Answer.Failure(testFailure)

        ConsentMode.entries.forEach { mode ->
            givenPolicy(ConsentPolicy(mode = mode))

            val expected = ConsentState(denied, isPending = mode != ConsentMode.OFF)
            assertEquals(mode.name, Answer.Success(expected), resolve())
        }
    }

    // The language is only a hint: the time zone is looked at too.

    @Test
    fun `Given the locale country is in the region When resolved Then it is denied and pending`() = runTest {
        regionCountryCodes.forEach { countryCode ->
            givenCountry(countryCode, DeviceCountry.Source.LOCALE)

            assertEquals(countryCode, Answer.Success(ConsentState(denied, isPending = true)), resolve())
        }
    }

    @Test
    fun `Given the locale country is outside and the time zone inside When resolved Then it is pending`() = runTest {
        givenCountry("US", DeviceCountry.Source.LOCALE)
        givenTimeZoneCountry("ES")

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), resolve())
    }

    @Test
    fun `Given the locale country and the time zone are outside When resolved Then it is not pending`() = runTest {
        givenCountry("US", DeviceCountry.Source.LOCALE)
        givenTimeZoneCountry("US")

        assertEquals(Answer.Success(ConsentState(granted, isPending = false)), resolve())
    }

    @Test
    fun `Given locale outside and a time zone that is no country When resolved Then it is pending`() = runTest {
        givenCountry("US", DeviceCountry.Source.LOCALE)
        listOf("001", "UTC", "").forEach { timeZoneCountry ->
            givenTimeZoneCountry(timeZoneCountry)

            assertEquals(timeZoneCountry, Answer.Success(ConsentState(denied, isPending = true)), resolve())
        }
    }

    @Test
    fun `Given locale outside and the time zone fails When resolved Then it is pending`() = runTest {
        givenCountry("US", DeviceCountry.Source.LOCALE)
        coEvery { repository.getTimeZoneCountryCode() } returns Answer.Failure(testFailure)

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), resolve())
    }

    @Test
    fun `Given locale outside and the time zone is an extra country When resolved Then it is pending`() = runTest {
        givenPolicy(ConsentPolicy(mode = ConsentMode.REGION, extraCountries = setOf("BR")))
        givenCountry("US", DeviceCountry.Source.LOCALE)
        givenTimeZoneCountry("BR")

        assertEquals(Answer.Success(ConsentState(denied, isPending = true)), resolve())
    }

    @Test
    fun `Given locale and time zone outside and OFF When resolved Then it is granted and not pending`() = runTest {
        givenPolicy(ConsentPolicy(mode = ConsentMode.OFF))
        givenCountry("US", DeviceCountry.Source.LOCALE)
        givenTimeZoneCountry("US")

        assertEquals(Answer.Success(ConsentState(granted, isPending = false)), resolve())
    }

    @Test
    fun `Given locale outside, time zone inside and OFF When resolved Then it is denied and not pending`() = runTest {
        givenPolicy(ConsentPolicy(mode = ConsentMode.OFF))
        givenCountry("US", DeviceCountry.Source.LOCALE)
        givenTimeZoneCountry("ES")

        assertEquals(Answer.Success(ConsentState(denied, isPending = false)), resolve())
    }

    // The policy.

    @Test
    fun `Given the policy cannot be read When resolved Then nobody is asked and the region is denied`() = runTest {
        coEvery { repository.getPolicy() } returns Answer.Failure(testFailure)
        givenCountry("ES", DeviceCountry.Source.NETWORK)

        assertEquals(Answer.Success(ConsentState(denied, isPending = false)), resolve())
    }

    @Test
    fun `Given the policy cannot be read and an unknown country When resolved Then nobody is asked and it is denied`() =
        runTest {
            coEvery { repository.getPolicy() } returns Answer.Failure(testFailure)
            givenCountry(DeviceCountry.FALLBACK_COUNTRY_CODE, DeviceCountry.Source.FALLBACK)

            assertEquals(Answer.Success(ConsentState(denied, isPending = false)), resolve())
        }

    @Test
    fun `Given the policy cannot be read and a country outside When resolved Then it is granted and not asked`() =
        runTest {
            coEvery { repository.getPolicy() } returns Answer.Failure(testFailure)
            givenCountry("US", DeviceCountry.Source.NETWORK)

            assertEquals(Answer.Success(ConsentState(granted, isPending = false)), resolve())
        }

    // collectsWhenNotAsked = true.

    private suspend fun resolveCollectingIn(
        mode: ConsentMode,
        countryCode: String,
    ): Answer<ConsentState, Failure> {
        givenPolicy(ConsentPolicy(mode = mode))
        givenCountry(countryCode, DeviceCountry.Source.NETWORK)
        return collectingUseCase(ResolveConsentRequirementUseCase.Params)
    }

    @Test
    fun `Given collectsWhenNotAsked and OFF in the region When resolved Then it is granted and not pending`() =
        runTest {
            regionCountryCodes.forEach { countryCode ->
                assertEquals(
                    countryCode,
                    Answer.Success(ConsentState(granted, isPending = false)),
                    resolveCollectingIn(ConsentMode.OFF, countryCode),
                )
            }
        }

    @Test
    fun `Given collectsWhenNotAsked and OFF outside the region When resolved Then it is granted and not pending`() =
        runTest {
            outsideCountryCodes.forEach { countryCode ->
                assertEquals(
                    countryCode,
                    Answer.Success(ConsentState(granted, isPending = false)),
                    resolveCollectingIn(ConsentMode.OFF, countryCode),
                )
            }
        }

    @Test
    fun `Given collectsWhenNotAsked and OFF with an unknown country When resolved Then it is granted`() = runTest {
        givenPolicy(ConsentPolicy(mode = ConsentMode.OFF))
        coEvery { repository.getDeviceCountry() } returns Answer.Failure(testFailure)

        assertEquals(
            Answer.Success(ConsentState(granted, isPending = false)),
            collectingUseCase(ResolveConsentRequirementUseCase.Params),
        )
    }

    @Test
    fun `Given collectsWhenNotAsked and an unreadable policy in the region When resolved Then it is denied`() =
        runTest {
            coEvery { repository.getPolicy() } returns Answer.Failure(testFailure)
            givenCountry("ES", DeviceCountry.Source.NETWORK)

            assertEquals(
                Answer.Success(ConsentState(denied, isPending = false)),
                collectingUseCase(ResolveConsentRequirementUseCase.Params),
            )
        }

    @Test
    fun `Given collectsWhenNotAsked and an unreadable policy outside the region When resolved Then it is granted`() =
        runTest {
            coEvery { repository.getPolicy() } returns Answer.Failure(testFailure)
            givenCountry("US", DeviceCountry.Source.NETWORK)

            assertEquals(
                Answer.Success(ConsentState(granted, isPending = false)),
                collectingUseCase(ResolveConsentRequirementUseCase.Params),
            )
        }

    @Test
    fun `Given collectsWhenNotAsked and REGION in the region When resolved Then it is denied and pending`() = runTest {
        regionCountryCodes.forEach { countryCode ->
            assertEquals(
                countryCode,
                Answer.Success(ConsentState(denied, isPending = true)),
                resolveCollectingIn(ConsentMode.REGION, countryCode),
            )
        }
    }

    @Test
    fun `Given collectsWhenNotAsked and EVERYONE When resolved Then it is denied and pending`() = runTest {
        (regionCountryCodes + outsideCountryCodes).forEach { countryCode ->
            assertEquals(
                countryCode,
                Answer.Success(ConsentState(denied, isPending = true)),
                resolveCollectingIn(ConsentMode.EVERYONE, countryCode),
            )
        }
    }

    @Test
    fun `Given collectsWhenNotAsked and REGION outside the region When resolved Then it is granted as before`() =
        runTest {
            outsideCountryCodes.forEach { countryCode ->
                assertEquals(
                    countryCode,
                    Answer.Success(ConsentState(granted, isPending = false)),
                    resolveCollectingIn(ConsentMode.REGION, countryCode),
                )
            }
        }
}
