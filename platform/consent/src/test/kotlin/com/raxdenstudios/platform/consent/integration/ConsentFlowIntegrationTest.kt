package com.raxdenstudios.platform.consent.integration

import android.content.SharedPreferences
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLaunchLocalDataSourceImpl
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLocalDataSourceImpl
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentPolicyLocalDataSourceImpl
import com.raxdenstudios.platform.consent.data.datasource.local.DeviceCountryLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.TimeZoneCountryLocalDataSourceImpl
import com.raxdenstudios.platform.consent.data.datasource.remote.ConsentServicesDataSource
import com.raxdenstudios.platform.consent.data.datasource.remote.ConsentServicesDataSourceImpl
import com.raxdenstudios.platform.consent.data.repository.ConsentRepositoryImpl
import com.raxdenstudios.platform.consent.domain.ApplyConsentUseCase
import com.raxdenstudios.platform.consent.domain.ApplyConsentUseCaseImpl
import com.raxdenstudios.platform.consent.domain.GetConsentOptionsUseCase
import com.raxdenstudios.platform.consent.domain.GetConsentOptionsUseCaseImpl
import com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCase
import com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCaseImpl
import com.raxdenstudios.platform.consent.domain.RefreshConsentPolicyUseCase
import com.raxdenstudios.platform.consent.domain.RefreshConsentPolicyUseCaseImpl
import com.raxdenstudios.platform.consent.domain.RegisterConsentLaunchUseCase
import com.raxdenstudios.platform.consent.domain.RegisterConsentLaunchUseCaseImpl
import com.raxdenstudios.platform.consent.domain.ResolveConsentRequirementUseCaseImpl
import com.raxdenstudios.platform.consent.domain.SaveConsentUseCase
import com.raxdenstudios.platform.consent.domain.SaveConsentUseCaseImpl
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentOptions
import com.raxdenstudios.platform.consent.domain.model.ConsentRemoteParams
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.domain.model.DeviceCountry
import com.raxdenstudios.platform.consent.domain.model.SavedConsent
import com.raxdenstudios.platform.consent.test.newSharedPreferences
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.featureflag.domain.GetRemoteParamUseCase
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Real data sources over real preferences and real use cases; only what the device and Firebase give is faked. Each
 * `Process` is one start of the app: a new one is built over the same preferences.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class ConsentFlowIntegrationTest {

    private lateinit var sharedPreferences: SharedPreferences

    private val remote = FakeRemoteConfig()
    private var collectsWhenNotAsked = false

    @Before
    fun setUp() {
        sharedPreferences = newSharedPreferences()
    }

    /** A process that already has the policy of a first process that received the screen enabled. */
    private suspend fun startProcessWithRegionPolicy(
        country: DeviceCountry = DeviceCountry("ES", DeviceCountry.Source.SIM),
    ): Process {
        remote.screenEnabled = "true"
        startProcess(country).refresh(RefreshConsentPolicyUseCase.Params)
        return startProcess(country)
    }

    private fun startProcess(
        country: DeviceCountry = DeviceCountry("ES", DeviceCountry.Source.SIM),
        servicesDataSource: ConsentServicesDataSource? = null,
        consentLocalDataSource: ConsentLocalDataSource? = null,
    ) = Process(
        sharedPreferences = sharedPreferences,
        country = country,
        remote = remote,
        collectsWhenNotAsked = collectsWhenNotAsked,
        servicesDataSource = servicesDataSource,
        consentLocalDataSource = consentLocalDataSource,
    )

    @Test
    fun `Given a fresh install in the region Then in the first process nobody is asked and nothing is collected`() =
        runTest {
            val process = startProcess()

            assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = false)), process.state())
            process.apply(ApplyConsentUseCase.Params)
            assertEquals(listOf(Consent.denied), process.services.applied)
        }

    @Test
    fun `Given the screen enabled with nothing saved in the region Then collection is denied and the user is asked`() =
        runTest {
            val process = startProcessWithRegionPolicy()

            assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = true)), process.state())
        }

    @Test
    fun `Given the screen enabled in the region When the consent is applied Then the services are turned off`() =
        runTest {
            val process = startProcessWithRegionPolicy()

            process.apply(ApplyConsentUseCase.Params)

            assertEquals(listOf(Consent.denied), process.services.applied)
        }

    @Test
    fun `Given the screen enabled in the first process Then it asks in the second with show_on_launch 1 and 2`() =
        runTest {
            listOf(1L, 2L).forEach { launch ->
                sharedPreferences = newSharedPreferences()
                remote.screenEnabled = "true"
                remote.showOnLaunch = launch
                val first = startProcess()
                first.refresh(RefreshConsentPolicyUseCase.Params)
                first.registerLaunch(RegisterConsentLaunchUseCase.Params)

                assertEquals(
                    "launch $launch",
                    Answer.Success(ConsentState(Consent.denied, true)),
                    startProcess().state(),
                )
            }
        }

    @Test
    fun `Given the screen enabled in the first process Then it asks in the third with show_on_launch 3`() = runTest {
        remote.screenEnabled = "true"
        remote.showOnLaunch = 3L
        val first = startProcess()
        first.refresh(RefreshConsentPolicyUseCase.Params)
        first.registerLaunch(RegisterConsentLaunchUseCase.Params)
        val second = startProcess()
        second.registerLaunch(RegisterConsentLaunchUseCase.Params)

        assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = false)), second.state())
        assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = true)), startProcess().state())
    }

    @Test
    fun `Given the screen disabled in the first process Then nobody is asked in any later process`() = runTest {
        remote.screenEnabled = "false"
        val first = startProcess()
        first.refresh(RefreshConsentPolicyUseCase.Params)
        first.registerLaunch(RegisterConsentLaunchUseCase.Params)

        repeat(3) {
            val process = startProcess()
            assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = false)), process.state())
            process.registerLaunch(RegisterConsentLaunchUseCase.Params)
        }
    }

    @Test
    fun `Given no Remote Config at all Then nobody is asked in any process`() = runTest {
        remote.fails = true
        repeat(3) {
            val process = startProcess()
            process.refresh(RefreshConsentPolicyUseCase.Params)
            process.registerLaunch(RegisterConsentLaunchUseCase.Params)

            assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = false)), process.state())
        }
    }

    @Test
    fun `Given a fresh install outside the region Then it is granted and not asked`() = runTest {
        val process = startProcess(DeviceCountry("US", DeviceCountry.Source.NETWORK))

        assertEquals(Answer.Success(ConsentState(Consent.granted, isPending = false)), process.state())
    }

    @Test
    fun `Given the first start outside the region with nothing saved Then collection is on and nobody is asked`() =
        runTest {
            val process = startProcess(country = DeviceCountry("US", DeviceCountry.Source.NETWORK))

            assertEquals(Answer.Success(ConsentState(Consent.granted, isPending = false)), process.state())
        }

    @Test
    fun `Given the user accepts When the app starts again Then collection is on and nobody is asked`() = runTest {
        val first = startProcess()
        first.save(SaveConsentUseCase.Params(Consent.granted))

        val second = startProcess()

        assertEquals(Answer.Success(ConsentState(Consent.granted, isPending = false)), second.state())
        second.apply(ApplyConsentUseCase.Params)
        assertEquals(listOf(Consent.granted), second.services.applied)
    }

    @Test
    fun `Given the user accepts When saved Then the services are applied and the answer is the new state`() = runTest {
        val process = startProcess()

        process.save(SaveConsentUseCase.Params(Consent(analytics = true, crashReports = false)))

        assertEquals(listOf(Consent(analytics = true, crashReports = false)), process.services.applied)
        assertEquals(0, process.services.resets)
        assertEquals(
            Answer.Success(ConsentState(Consent(analytics = true, crashReports = false), isPending = false)),
            process.state(),
        )
    }

    @Test
    fun `Given the user rejects When saved Then analytics is reset`() = runTest {
        val process = startProcess()

        process.save(SaveConsentUseCase.Params(Consent.denied))

        assertEquals(1, process.services.resets)
    }

    @Test
    fun `Given a refresh with consent_mode off When it runs Then the current process does not change`() = runTest {
        val process = startProcessWithRegionPolicy()
        remote.mode = "off"

        process.refresh(RefreshConsentPolicyUseCase.Params)

        assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = true)), process.state())
    }

    @Test
    fun `Given consent_mode off saved and a new start in the region Then collection stays off and nobody is asked`() =
        runTest {
            remote.mode = "off"
            startProcess().refresh(RefreshConsentPolicyUseCase.Params)

            val next = startProcess()

            assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = false)), next.state())
            next.apply(ApplyConsentUseCase.Params)
            assertEquals(listOf(Consent.denied), next.services.applied)
        }

    @Test
    fun `Given an all yes answer, then consent_mode off and a new version Then the region is never turned on`() =
        runTest {
            startProcess().save(SaveConsentUseCase.Params(Consent.granted))
            remote.mode = "off"
            remote.version = 2L
            startProcess().refresh(RefreshConsentPolicyUseCase.Params)

            val next = startProcess()

            assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = false)), next.state())
        }

    @Test
    fun `Given an all yes answer, consent_mode off and a new version outside the region Then the answer is kept`() =
        runTest {
            val outside = DeviceCountry("US", DeviceCountry.Source.NETWORK)
            startProcess(outside).save(SaveConsentUseCase.Params(Consent(analytics = true, crashReports = false)))
            remote.mode = "off"
            remote.version = 2L
            startProcess(outside).refresh(RefreshConsentPolicyUseCase.Params)

            val next = startProcess(outside)

            assertEquals(
                Answer.Success(ConsentState(Consent(analytics = true, crashReports = false), isPending = false)),
                next.state(),
            )
        }

    @Test
    fun `Given an answer and a new version in mode region When the app starts again Then the user is asked again`() =
        runTest {
            startProcess().save(SaveConsentUseCase.Params(Consent.granted))
            remote.version = 2L
            startProcess().refresh(RefreshConsentPolicyUseCase.Params)

            val next = startProcess()

            assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = true)), next.state())
        }

    @Test
    fun `Given a new version and the user answers again When the app starts Then the new answer is valid`() = runTest {
        remote.version = 2L
        startProcess().refresh(RefreshConsentPolicyUseCase.Params)
        startProcess().save(SaveConsentUseCase.Params(Consent.denied))

        val next = startProcess()

        assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = false)), next.state())
    }

    @Test
    fun `Given an extra country with a Brazilian SIM When the policy is saved Then the next start asks`() = runTest {
        val brazil = DeviceCountry("BR", DeviceCountry.Source.SIM)
        assertEquals(Answer.Success(ConsentState(Consent.granted, isPending = false)), startProcess(brazil).state())
        remote.extraCountries = "br"
        startProcess(brazil).refresh(RefreshConsentPolicyUseCase.Params)

        assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = true)), startProcess(brazil).state())
    }

    @Test
    fun `Given an answer of RadioSquare and no saved policy When the app starts Then it stays applied`() = runTest {
        sharedPreferences.edit().putString("data_collection_consent", """{"analytics":true,"crashReports":true}""")
            .commit()
        val process = startProcess()

        assertEquals(Answer.Success(ConsentState(Consent.granted, isPending = false)), process.state())
        process.apply(ApplyConsentUseCase.Params)
        assertEquals(listOf(Consent.granted), process.services.applied)
    }

    @Test
    fun `Given an answer of RadioSquare without a version When the app starts Then it is valid`() = runTest {
        sharedPreferences.edit().putString("data_collection_consent", """{"analytics":true,"crashReports":false}""")
            .commit()

        val process = startProcess()

        assertEquals(
            Answer.Success(ConsentState(Consent(analytics = true, crashReports = false), isPending = false)),
            process.state(),
        )
    }

    @Test
    fun `Given a refresh that cannot read Remote Config When it runs Then the saved policy stays`() = runTest {
        startProcess().save(SaveConsentUseCase.Params(Consent.granted))
        remote.version = 3L
        startProcess().refresh(RefreshConsentPolicyUseCase.Params)
        remote.fails = true

        val result = startProcess().refresh(RefreshConsentPolicyUseCase.Params)

        assertEquals(true, result is Answer.Failure)
        assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = true)), startProcess().state())
    }

    @Test
    fun `Given consent_show_on_launch 3 saved When the app starts three times Then the user is asked in the third`() =
        runTest {
            remote.showOnLaunch = 3L
            startProcess().refresh(RefreshConsentPolicyUseCase.Params)
            val denied = Answer.Success(ConsentState(Consent.denied, isPending = false))
            val asked = Answer.Success(ConsentState(Consent.denied, isPending = true))

            val launch1 = startProcess().also { it.registerLaunch(RegisterConsentLaunchUseCase.Params) }
            val launch2 = startProcess().also { it.registerLaunch(RegisterConsentLaunchUseCase.Params) }
            val launch3 = startProcess()

            assertEquals(denied, launch1.state())
            assertEquals(denied, launch2.state())
            assertEquals(asked, launch3.state())
        }

    @Test
    fun `Given a value received in the first process When it runs Then it applies only in the second process`() =
        runTest {
            val first = startProcessWithRegionPolicy()
            remote.showOnLaunch = 3L

            first.refresh(RefreshConsentPolicyUseCase.Params)

            assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = true)), first.state())
            assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = false)), startProcess().state())
        }

    @Test
    fun `Given processes without an activity When the app starts again Then the launch is not counted`() = runTest {
        remote.showOnLaunch = 2L
        startProcess().refresh(RefreshConsentPolicyUseCase.Params)

        repeat(3) { startProcess().state() }

        assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = false)), startProcess().state())
    }

    @Test
    fun `Given the launch is not reached When the consent is applied Then the services are turned off`() = runTest {
        remote.showOnLaunch = 5L
        startProcess().refresh(RefreshConsentPolicyUseCase.Params)
        val process = startProcess()

        process.apply(ApplyConsentUseCase.Params)

        assertEquals(listOf(Consent.denied), process.services.applied)
    }

    @Test
    fun `Given a process that registers its launch twice When the next one starts Then it counts once`() = runTest {
        remote.showOnLaunch = 2L
        startProcess().refresh(RefreshConsentPolicyUseCase.Params)
        val first = startProcess()
        first.registerLaunch(RegisterConsentLaunchUseCase.Params)
        first.registerLaunch(RegisterConsentLaunchUseCase.Params)

        assertEquals(
            Answer.Success(ConsentState(Consent.denied, isPending = true)),
            startProcess().state(),
        )
        assertEquals(
            Answer.Success(ConsentState(Consent.denied, isPending = false)),
            first.state(),
        )
    }

    @Test
    fun `Given the separate choices are opened in the region Then nothing is collected until the save`() = runTest {
        val process = startProcessWithRegionPolicy()
        val options = (process.getOptions(GetConsentOptionsUseCase.Params) as Answer.Success).value

        assertEquals(ConsentOptions(), options)
        assertEquals(Answer.Success(ConsentState(Consent.denied, isPending = true)), process.state())
        assertEquals(emptyList<Consent>(), process.services.applied)

        process.save(SaveConsentUseCase.Params(Consent(options.isAnalyticsOn, options.isCrashReportsOn)))

        assertEquals(listOf(Consent.granted), process.services.applied)
        assertEquals(Answer.Success(ConsentState(Consent.granted, isPending = false)), process.state())
    }

    @Test
    fun `Given consent_choose_separately false received in the first process Then it applies in the second`() =
        runTest {
            val first = startProcess()
            remote.chooseSeparately = "false"
            remote.analyticsDefault = "false"

            first.refresh(RefreshConsentPolicyUseCase.Params)

            assertEquals(
                Answer.Success(ConsentOptions()),
                first.getOptions(GetConsentOptionsUseCase.Params),
            )
            assertEquals(
                Answer.Success(ConsentOptions(canChooseSeparately = false, isAnalyticsOn = false)),
                startProcess().getOptions(GetConsentOptionsUseCase.Params),
            )
        }

    private val denied = Answer.Success(ConsentState(Consent.denied, isPending = false))
    private val asked = Answer.Success(ConsentState(Consent.denied, isPending = true))
    private val granted = Answer.Success(ConsentState(Consent.granted, isPending = false))

    private suspend fun receiveInProcess1() {
        startProcess().refresh(RefreshConsentPolicyUseCase.Params)
    }

    @Test
    fun `Given the screen disabled in the first process Then from the second nobody is asked at any launch`() =
        runTest {
            val outside = DeviceCountry("US", DeviceCountry.Source.NETWORK)
            listOf(1L, 2L, 3L).forEach { launch ->
                sharedPreferences = newSharedPreferences()
                remote.screenEnabled = "false"
                remote.showOnLaunch = launch
                receiveInProcess1()

                val inRegion = startProcess()
                assertEquals("launch $launch", denied, inRegion.state())
                inRegion.apply(ApplyConsentUseCase.Params)
                assertEquals(listOf(Consent.denied), inRegion.services.applied)
                assertEquals("launch $launch", granted, startProcess(outside).state())
            }
        }

    @Test
    fun `Given a region policy When the screen is disabled remotely Then this process still asks`() = runTest {
        val first = startProcessWithRegionPolicy()
        remote.screenEnabled = "false"

        first.refresh(RefreshConsentPolicyUseCase.Params)

        assertEquals(asked, first.state())
    }

    @Test
    fun `Given the screen disabled and a version rise Then from the second process nobody is asked`() = runTest {
        startProcess().save(SaveConsentUseCase.Params(Consent.granted))
        remote.screenEnabled = "false"
        remote.version = 2L
        receiveInProcess1()

        assertEquals(denied, startProcess().state())
        assertEquals(granted, startProcess(DeviceCountry("US", DeviceCountry.Source.NETWORK)).state())
    }

    @Test
    fun `Given a saved yes and the screen disabled without a version rise Then the yes stays applied`() = runTest {
        startProcess().save(SaveConsentUseCase.Params(Consent.granted))
        remote.screenEnabled = "false"
        receiveInProcess1()

        val next = startProcess()

        assertEquals(granted, next.state())
        next.apply(ApplyConsentUseCase.Params)
        assertEquals(listOf(Consent.granted), next.services.applied)
    }

    @Test
    fun `Given the screen disabled and then enabled again Then the user is asked again from the next process`() =
        runTest {
            remote.screenEnabled = "false"
            receiveInProcess1()
            assertEquals(denied, startProcess().state())

            remote.screenEnabled = "true"
            startProcess().refresh(RefreshConsentPolicyUseCase.Params)

            assertEquals(asked, startProcess().state())
        }

    // The app collects when nobody is asked (collectsWhenNotAsked = true).

    @Test
    fun `Given collectsWhenNotAsked and a fresh install in the region Then process 1 is granted and not asked`() =
        runTest {
            collectsWhenNotAsked = true
            val process = startProcess()

            assertEquals(granted, process.state())
            process.apply(ApplyConsentUseCase.Params)
            assertEquals(listOf(Consent.granted), process.services.applied)
        }

    @Test
    fun `Given collectsWhenNotAsked and the screen false Then it stays granted in the later processes`() = runTest {
        collectsWhenNotAsked = true
        remote.screenEnabled = "false"
        receiveInProcess1()

        repeat(3) {
            val process = startProcess()
            assertEquals(granted, process.state())
            process.registerLaunch(RegisterConsentLaunchUseCase.Params)
        }
    }

    @Test
    fun `Given collectsWhenNotAsked and the screen true Then process 2 is denied and asked`() = runTest {
        collectsWhenNotAsked = true
        val first = startProcess()
        assertEquals(granted, first.state())
        remote.screenEnabled = "true"
        first.refresh(RefreshConsentPolicyUseCase.Params)

        val second = startProcess()

        assertEquals(asked, second.state())
        second.apply(ApplyConsentUseCase.Params)
        assertEquals(listOf(Consent.denied), second.services.applied)
    }

    @Test
    fun `Given collectsWhenNotAsked and a no saved from Settings Then the next process is denied`() = runTest {
        collectsWhenNotAsked = true
        startProcess().save(SaveConsentUseCase.Params(Consent.denied))
        remote.screenEnabled = "false"
        receiveInProcess1()

        val next = startProcess()

        assertEquals(denied, next.state())
        next.apply(ApplyConsentUseCase.Params)
        assertEquals(listOf(Consent.denied), next.services.applied)
    }

    @Test
    fun `Given collectsWhenNotAsked and crash reporting not available Then crash reports stay off`() = runTest {
        collectsWhenNotAsked = true
        val firebaseAnalytics: FirebaseAnalytics = mockk(relaxed = true)
        val firebaseCrashlytics: FirebaseCrashlytics = mockk(relaxed = true)
        val process = startProcess(
            servicesDataSource = ConsentServicesDataSourceImpl(
                firebaseAnalytics = { firebaseAnalytics },
                firebaseCrashlytics = { firebaseCrashlytics },
                isCrashReportingAvailable = false,
            ),
        )

        process.apply(ApplyConsentUseCase.Params)

        verify(exactly = 1) { firebaseAnalytics.setAnalyticsCollectionEnabled(true) }
        verify(exactly = 1) { firebaseCrashlytics.isCrashlyticsCollectionEnabled = false }
        verify(exactly = 0) { firebaseCrashlytics.isCrashlyticsCollectionEnabled = true }
    }

    @Test
    fun `Given collectsWhenNotAsked and a state that cannot be read Then the services are denied`() = runTest {
        collectsWhenNotAsked = true
        val process = startProcess(consentLocalDataSource = UnreadableConsent)

        process.apply(ApplyConsentUseCase.Params)

        assertEquals(listOf(Consent.denied), process.services.applied)
    }

    private class Process(
        sharedPreferences: SharedPreferences,
        country: DeviceCountry,
        remote: GetRemoteParamUseCase,
        collectsWhenNotAsked: Boolean,
        servicesDataSource: ConsentServicesDataSource?,
        consentLocalDataSource: ConsentLocalDataSource?,
    ) {

        val services = FakeServices()

        private val repository = ConsentRepositoryImpl(
            consentLocalDataSource = consentLocalDataSource ?: ConsentLocalDataSourceImpl(sharedPreferences),
            policyLocalDataSource = ConsentPolicyLocalDataSourceImpl(sharedPreferences),
            launchLocalDataSource = ConsentLaunchLocalDataSourceImpl(sharedPreferences),
            deviceCountryLocalDataSource = FakeDeviceCountry(country),
            timeZoneCountryLocalDataSource = TimeZoneCountryLocalDataSourceImpl(timeZoneId = { "America/New_York" }),
            servicesDataSource = servicesDataSource ?: services,
        )
        private val observe: ObserveConsentStateUseCase = ObserveConsentStateUseCaseImpl(
            repository = repository,
            resolveConsentRequirementUseCase = ResolveConsentRequirementUseCaseImpl(repository, collectsWhenNotAsked),
        )

        val apply: ApplyConsentUseCase = ApplyConsentUseCaseImpl(observe, repository)
        val save: SaveConsentUseCase = SaveConsentUseCaseImpl(repository)
        val getOptions: GetConsentOptionsUseCase = GetConsentOptionsUseCaseImpl(repository)
        val registerLaunch: RegisterConsentLaunchUseCase = RegisterConsentLaunchUseCaseImpl(repository)
        val refresh: RefreshConsentPolicyUseCase = RefreshConsentPolicyUseCaseImpl(remote, repository)

        suspend fun state(): Answer<ConsentState, Failure> = observe(ObserveConsentStateUseCase.Params).first()
    }

    private object UnreadableConsent : ConsentLocalDataSource {

        override fun observe(): Flow<Answer<SavedConsent?, Failure>> =
            flowOf(Answer.Failure(Failure.Unknown("cannot read")))

        override suspend fun save(
            consent: SavedConsent,
        ): Answer<Unit, Failure> = Answer.Failure(Failure.Unknown("cannot save"))
    }

    private class FakeDeviceCountry(
        private val country: DeviceCountry,
    ) : DeviceCountryLocalDataSource {

        override suspend fun getDeviceCountry(): Answer<DeviceCountry, Failure> = Answer.Success(country)
    }

    private class FakeServices : ConsentServicesDataSource {

        val applied = mutableListOf<Consent>()
        var resets = 0

        override suspend fun apply(
            consent: Consent,
        ): Answer<Unit, Failure> {
            applied += consent
            return Answer.Success(Unit)
        }

        override suspend fun resetAnalytics(): Answer<Unit, Failure> {
            resets++
            return Answer.Success(Unit)
        }
    }

    private class FakeRemoteConfig : GetRemoteParamUseCase {

        var screenEnabled = "true"
        var mode = "region"
        var extraCountries = ""
        var version = 1L
        var showOnLaunch = 1L
        var chooseSeparately = "true"
        var analyticsDefault = "true"
        var crashReportsDefault = "true"
        var fails = false

        @Suppress("UNCHECKED_CAST")
        override suspend fun <T : Any> invoke(
            params: GetRemoteParamUseCase.Params<T>,
        ): Answer<T, Failure> {
            if (fails) return Answer.Failure(Failure.Unknown("remote config failed"))
            val value: Any = when (params.param) {
                ConsentRemoteParams.ScreenEnabled -> screenEnabled
                ConsentRemoteParams.Mode -> mode
                ConsentRemoteParams.ExtraCountries -> extraCountries
                ConsentRemoteParams.Version -> version
                ConsentRemoteParams.ShowOnLaunch -> showOnLaunch
                ConsentRemoteParams.ChooseSeparately -> chooseSeparately
                ConsentRemoteParams.AnalyticsDefault -> analyticsDefault
                ConsentRemoteParams.CrashReportsDefault -> crashReportsDefault
                else -> error("Unexpected param ${params.param}")
            }
            return Answer.Success(value as T)
        }
    }
}
