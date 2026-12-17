package com.raxdenstudios.platform.consent.data.repository

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLaunchLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentPolicyLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.DeviceCountryLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.TimeZoneCountryLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.remote.ConsentServicesDataSource
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentMode
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.DeviceCountry
import com.raxdenstudios.platform.consent.domain.model.SavedConsent
import com.raxdenstudios.platform.consent.test.testFailure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class ConsentRepositoryImplTest {

    private val consentLocalDataSource: ConsentLocalDataSource = mockk()
    private val policyLocalDataSource: ConsentPolicyLocalDataSource = mockk()
    private val launchLocalDataSource: ConsentLaunchLocalDataSource = mockk()
    private val deviceCountryLocalDataSource: DeviceCountryLocalDataSource = mockk()
    private val timeZoneCountryLocalDataSource: TimeZoneCountryLocalDataSource = mockk()
    private val servicesDataSource: ConsentServicesDataSource = mockk()

    private val repository = ConsentRepositoryImpl(
        consentLocalDataSource = consentLocalDataSource,
        policyLocalDataSource = policyLocalDataSource,
        launchLocalDataSource = launchLocalDataSource,
        deviceCountryLocalDataSource = deviceCountryLocalDataSource,
        timeZoneCountryLocalDataSource = timeZoneCountryLocalDataSource,
        servicesDataSource = servicesDataSource,
    )

    private val saved = SavedConsent(analytics = true, crashReports = false, version = 2)
    private val policy = ConsentPolicy(mode = ConsentMode.EVERYONE, extraCountries = setOf("BR"), version = 2)

    @Test
    fun `Given a saved answer When it is observed Then the flow of the data source is returned`() = runTest {
        every { consentLocalDataSource.observe() } returns flowOf(Answer.Success(saved))

        repository.observeConsent().test {
            assertEquals(Answer.Success(saved), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given a data source that fails When the answer is observed Then the failure is passed on`() = runTest {
        every { consentLocalDataSource.observe() } returns flowOf(Answer.Failure(testFailure))

        repository.observeConsent().test {
            assertEquals(Answer.Failure(testFailure), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given an answer When it is saved Then the data source saves it and its result is returned`() = runTest {
        coEvery { consentLocalDataSource.save(any()) } returns Answer.Failure(testFailure)

        val result = repository.saveConsent(saved)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 1) { consentLocalDataSource.save(saved) }
    }

    @Test
    fun `Given a consent When it is applied Then the services data source applies it`() = runTest {
        coEvery { servicesDataSource.apply(any()) } returns Answer.Success(Unit)

        val result = repository.applyConsent(Consent.granted)

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { servicesDataSource.apply(Consent.granted) }
    }

    @Test
    fun `Given the services fail When a consent is applied Then the failure is returned`() = runTest {
        coEvery { servicesDataSource.apply(any()) } returns Answer.Failure(testFailure)

        assertEquals(Answer.Failure(testFailure), repository.applyConsent(Consent.denied))
    }

    @Test
    fun `Given analytics When it is reset Then the services data source resets it`() = runTest {
        coEvery { servicesDataSource.resetAnalytics() } returns Answer.Success(Unit)

        val result = repository.resetAnalytics()

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { servicesDataSource.resetAnalytics() }
    }

    @Test
    fun `Given a policy When it is read Then the policy data source answers`() = runTest {
        coEvery { policyLocalDataSource.get() } returns Answer.Success(policy)

        assertEquals(Answer.Success(policy), repository.getPolicy())
    }

    @Test
    fun `Given a policy When it is saved Then the policy data source saves it`() = runTest {
        coEvery { policyLocalDataSource.save(any()) } returns Answer.Success(Unit)

        val result = repository.savePolicy(policy)

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { policyLocalDataSource.save(policy) }
    }

    @Test
    fun `Given the policy cannot be saved When it is saved Then the failure is returned`() = runTest {
        coEvery { policyLocalDataSource.save(any()) } returns Answer.Failure(testFailure)

        assertEquals(Answer.Failure(testFailure), repository.savePolicy(policy))
    }

    @Test
    fun `Given a launch number When it is read Then the launch data source answers`() = runTest {
        coEvery { launchLocalDataSource.getNumber() } returns Answer.Success(3)

        assertEquals(Answer.Success(3), repository.getLaunchNumber())
    }

    @Test
    fun `Given the launch number cannot be read When it is read Then the failure is returned`() = runTest {
        coEvery { launchLocalDataSource.getNumber() } returns Answer.Failure(testFailure)

        assertEquals(Answer.Failure(testFailure), repository.getLaunchNumber())
    }

    @Test
    fun `Given a launch When it is registered Then the launch data source registers it`() = runTest {
        coEvery { launchLocalDataSource.register() } returns Answer.Success(Unit)

        val result = repository.registerLaunch()

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { launchLocalDataSource.register() }
    }

    @Test
    fun `Given the launch cannot be saved When it is registered Then the failure is returned`() = runTest {
        coEvery { launchLocalDataSource.register() } returns Answer.Failure(testFailure)

        assertEquals(Answer.Failure(testFailure), repository.registerLaunch())
    }

    @Test
    fun `Given a device country When it is read Then the device data source answers`() = runTest {
        val country = DeviceCountry("FR", DeviceCountry.Source.SIM)
        coEvery { deviceCountryLocalDataSource.getDeviceCountry() } returns Answer.Success(country)

        assertEquals(Answer.Success(country), repository.getDeviceCountry())
    }

    @Test
    fun `Given a time zone country When it is read Then the time zone data source answers`() = runTest {
        coEvery { timeZoneCountryLocalDataSource.getCountryCode() } returns Answer.Success("ES")

        assertEquals(Answer.Success("ES"), repository.getTimeZoneCountryCode())
    }

    @Test
    fun `Given the time zone fails When its country is read Then the failure is returned`() = runTest {
        coEvery { timeZoneCountryLocalDataSource.getCountryCode() } returns Answer.Failure(testFailure)

        assertEquals(Answer.Failure(testFailure), repository.getTimeZoneCountryCode())
    }
}
