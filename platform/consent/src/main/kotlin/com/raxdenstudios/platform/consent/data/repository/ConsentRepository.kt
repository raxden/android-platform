package com.raxdenstudios.platform.consent.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLaunchLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentPolicyLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.DeviceCountryLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.TimeZoneCountryLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.remote.ConsentServicesDataSource
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.DeviceCountry
import com.raxdenstudios.platform.consent.domain.model.SavedConsent
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow

/** The answer of the user, the policy that says who is asked, and the services they turn on or off. */
internal interface ConsentRepository {

    /** The saved answer; null until the user gives one. */
    fun observeConsent(): Flow<Answer<SavedConsent?, Failure>>

    suspend fun saveConsent(
        consent: SavedConsent,
    ): Answer<Unit, Failure>

    /** Turns the services on or off. */
    suspend fun applyConsent(
        consent: Consent,
    ): Answer<Unit, Failure>

    /** Forgets what analytics keeps on the device. */
    suspend fun resetAnalytics(): Answer<Unit, Failure>

    /** The policy of this process, see [ConsentPolicyLocalDataSource.get]. */
    suspend fun getPolicy(): Answer<ConsentPolicy, Failure>

    /** Keeps [policy] for the next process. */
    suspend fun savePolicy(
        policy: ConsentPolicy,
    ): Answer<Unit, Failure>

    /** Number of the launch this process is, see [ConsentLaunchLocalDataSource.getNumber]. */
    suspend fun getLaunchNumber(): Answer<Int, Failure>

    /** Counts this process as a launch, once. */
    suspend fun registerLaunch(): Answer<Unit, Failure>

    suspend fun getDeviceCountry(): Answer<DeviceCountry, Failure>

    /** Country of the time zone of the device, see [TimeZoneCountryLocalDataSource.getCountryCode]. */
    suspend fun getTimeZoneCountryCode(): Answer<String, Failure>
}

internal class ConsentRepositoryImpl(
    private val consentLocalDataSource: ConsentLocalDataSource,
    private val policyLocalDataSource: ConsentPolicyLocalDataSource,
    private val launchLocalDataSource: ConsentLaunchLocalDataSource,
    private val deviceCountryLocalDataSource: DeviceCountryLocalDataSource,
    private val timeZoneCountryLocalDataSource: TimeZoneCountryLocalDataSource,
    private val servicesDataSource: ConsentServicesDataSource,
) : ConsentRepository {

    override fun observeConsent(): Flow<Answer<SavedConsent?, Failure>> = consentLocalDataSource.observe()

    override suspend fun saveConsent(
        consent: SavedConsent,
    ): Answer<Unit, Failure> = consentLocalDataSource.save(consent)

    override suspend fun applyConsent(
        consent: Consent,
    ): Answer<Unit, Failure> = servicesDataSource.apply(consent)

    override suspend fun resetAnalytics(): Answer<Unit, Failure> = servicesDataSource.resetAnalytics()

    override suspend fun getPolicy(): Answer<ConsentPolicy, Failure> = policyLocalDataSource.get()

    override suspend fun savePolicy(
        policy: ConsentPolicy,
    ): Answer<Unit, Failure> = policyLocalDataSource.save(policy)

    override suspend fun getLaunchNumber(): Answer<Int, Failure> = launchLocalDataSource.getNumber()

    override suspend fun registerLaunch(): Answer<Unit, Failure> = launchLocalDataSource.register()

    override suspend fun getDeviceCountry(): Answer<DeviceCountry, Failure> =
        deviceCountryLocalDataSource.getDeviceCountry()

    override suspend fun getTimeZoneCountryCode(): Answer<String, Failure> =
        timeZoneCountryLocalDataSource.getCountryCode()
}
