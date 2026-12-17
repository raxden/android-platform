package com.raxdenstudios.platform.consent.di

import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import com.google.firebase.analytics.FirebaseAnalytics
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLaunchLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentPolicyLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.DeviceCountryLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.TimeZoneCountryLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.remote.ConsentServicesDataSource
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.ApplyConsentUseCase
import com.raxdenstudios.platform.consent.domain.GetConsentOptionsUseCase
import com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCase
import com.raxdenstudios.platform.consent.domain.RefreshConsentPolicyUseCase
import com.raxdenstudios.platform.consent.domain.RegisterConsentLaunchUseCase
import com.raxdenstudios.platform.consent.domain.RequestConsentUseCase
import com.raxdenstudios.platform.consent.domain.ResolveConsentRequirementUseCase
import com.raxdenstudios.platform.consent.domain.SaveConsentUseCase
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentMode
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.domain.model.DeviceCountry
import com.raxdenstudios.platform.consent.test.newSharedPreferences
import com.raxdenstudios.platform.consent.ui.consent.ConsentStateDelegate
import com.raxdenstudios.platform.consent.ui.consent.ConsentTracker
import com.raxdenstudios.platform.consent.ui.consent.ConsentViewModel
import com.raxdenstudios.platform.consent.ui.prompt.ConsentActivities
import com.raxdenstudios.platform.consent.ui.prompt.ConsentPrompt
import com.raxdenstudios.platform.consent.ui.settings.ConsentSettingsStateDelegate
import com.raxdenstudios.platform.consent.ui.settings.ConsentSettingsViewModel
import com.raxdenstudios.platform.core.di.CoreDILibrary
import com.raxdenstudios.platform.featureflag.domain.GetRemoteParamUseCase
import com.raxdenstudios.platform.ui.di.UIDILibrary
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class ConsentDILibraryTest {

    private var koin: Koin? = null

    @Before
    fun setUp() {
        mockkStatic(FirebaseAnalytics::class)
        every { FirebaseAnalytics.getInstance(any()) } returns mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        koin?.close()
        unmockkStatic(FirebaseAnalytics::class)
    }

    @Test
    fun `Given a blank privacy policy URL When constructed Then throws IllegalArgumentException`() {
        listOf("", "   ", "\n").forEach { url ->
            try {
                ConsentDILibrary(privacyPolicyUrl = url, isCrashReportingAvailable = true)
                fail("Expected IllegalArgumentException for '$url'")
            } catch (e: IllegalArgumentException) {
                assertEquals("privacyPolicyUrl must not be blank", e.message)
            }
        }
    }

    @Test
    fun `Given a URL When constructed Then builds the data, domain and UI modules`() {
        val library = ConsentDILibrary(privacyPolicyUrl = URL, isCrashReportingAvailable = false)

        assertEquals(3, library.getModules().size)
    }

    @Test
    fun `Given the default library When asking which activities may be covered Then every one is accepted`() {
        val field = ConsentDILibrary::class.java.getDeclaredField("canShowOver").apply { isAccessible = true }
        val library = ConsentDILibrary(privacyPolicyUrl = URL, isCrashReportingAvailable = true)

        @Suppress("UNCHECKED_CAST")
        val canShowOver = field.get(library) as (ComponentActivity) -> Boolean

        assertTrue(canShowOver(Robolectric.buildActivity(ComponentActivity::class.java).get()))
        assertTrue(canShowOver(mockk(relaxed = true)))
    }

    @Test
    fun `Given the library When initialized Then it does nothing`() {
        ConsentDILibrary(privacyPolicyUrl = URL, isCrashReportingAvailable = true).initialize()
    }

    @Test
    fun `Given the core and consent libraries When resolving every public use case Then each one is provided`() {
        val koin = startKoin()

        assertNotNull(koin.get<ObserveConsentStateUseCase>())
        assertNotNull(koin.get<SaveConsentUseCase>())
        assertNotNull(koin.get<RequestConsentUseCase>())
    }

    @Test
    fun `Given the default library When resolving the requirement Then it does not collect when nobody is asked`() =
        runTest {
            val koin = startKoin(repository = repositoryOffInRegion())

            assertEquals(
                Answer.Success(ConsentState(Consent.denied, isPending = false)),
                koin.get<ResolveConsentRequirementUseCase>()(ResolveConsentRequirementUseCase.Params),
            )
        }

    @Test
    fun `Given collectsWhenNotAsked When resolving the requirement Then it collects when nobody is asked`() = runTest {
        val koin = startKoin(collectsWhenNotAsked = true, repository = repositoryOffInRegion())

        assertEquals(
            Answer.Success(ConsentState(Consent.granted, isPending = false)),
            koin.get<ResolveConsentRequirementUseCase>()(ResolveConsentRequirementUseCase.Params),
        )
    }

    @Test
    fun `Given the libraries When resolving the request use case Then it is a single`() {
        val koin = startKoin()

        assertSame(koin.get<RequestConsentUseCase>(), koin.get<RequestConsentUseCase>())
    }

    @Test
    fun `Given the libraries When resolving the activities Then they are a single`() {
        val koin = startKoin()

        assertSame(koin.get<ConsentActivities>(), koin.get<ConsentActivities>())
    }

    @Test
    fun `Given the libraries When resolving the prompt Then it is provided`() {
        val koin = startKoin()

        assertNotNull(koin.get<ConsentPrompt>())
    }

    @Test
    fun `Given the core and consent libraries When resolving every internal use case Then each one is provided`() {
        val koin = startKoin()

        assertNotNull(koin.get<ApplyConsentUseCase>())
        assertNotNull(koin.get<RefreshConsentPolicyUseCase>())
        assertNotNull(koin.get<GetConsentOptionsUseCase>())
        assertNotNull(koin.get<RegisterConsentLaunchUseCase>())
        assertNotNull(koin.get<ResolveConsentRequirementUseCase>())
    }

    @Test
    fun `Given the core and consent libraries When resolving the data layer Then each piece is provided`() {
        val koin = startKoin()

        assertNotNull(koin.get<ConsentRepository>())
        assertNotNull(koin.get<ConsentServicesDataSource>())
        assertNotNull(koin.get<TimeZoneCountryLocalDataSource>())
    }

    @Test
    fun `Given the libraries When resolving the data sources of consent, policy and launch Then each is a single`() {
        val koin = startKoin()

        assertSame(koin.get<ConsentLaunchLocalDataSource>(), koin.get<ConsentLaunchLocalDataSource>())
        assertSame(koin.get<ConsentLocalDataSource>(), koin.get<ConsentLocalDataSource>())
        assertSame(koin.get<ConsentPolicyLocalDataSource>(), koin.get<ConsentPolicyLocalDataSource>())
    }

    @Test
    fun `Given the libraries When resolving the device country data source Then it is a single`() {
        val koin = startKoin()

        assertSame(koin.get<DeviceCountryLocalDataSource>(), koin.get<DeviceCountryLocalDataSource>())
    }

    @Test
    fun `Given the libraries When resolving two repositories Then they share the data sources`() {
        val koin = startKoin()

        assertNotSame(koin.get<ConsentRepository>(), koin.get<ConsentRepository>())
        assertSame(koin.get<ConsentLocalDataSource>(), koin.get<ConsentLocalDataSource>())
    }

    @Test
    fun `Given the libraries When resolving the delegates and the tracker Then each one is provided`() {
        val koin = startKoin()

        assertNotNull(koin.get<ConsentTracker>())
        assertNotNull(koin.get<ConsentStateDelegate>())
        assertNotNull(koin.get<ConsentSettingsStateDelegate>())
    }

    @Test
    fun `Given the libraries When resolving the view models Then each one is provided`() {
        val koin = startKoin()

        assertNotNull(koin.get<ConsentViewModel>())
        assertNotNull(koin.get<ConsentSettingsViewModel>())
    }

    @Test
    fun `Given a Koin without FirebaseAnalytics bound When the library loads Then it does not bind it`() {
        val koin = startKoin()

        assertEquals(null, koin.getOrNull<FirebaseAnalytics>())
    }

    private fun repositoryOffInRegion(): ConsentRepository = mockk {
        coEvery { getPolicy() } returns Answer.Success(ConsentPolicy(mode = ConsentMode.OFF))
        coEvery { getDeviceCountry() } returns Answer.Success(DeviceCountry("ES", DeviceCountry.Source.SIM))
    }

    private fun startKoin(
        collectsWhenNotAsked: Boolean = false,
        repository: ConsentRepository? = null,
    ): Koin {
        val consent = ConsentDILibrary(
            privacyPolicyUrl = URL,
            isCrashReportingAvailable = true,
            collectsWhenNotAsked = collectsWhenNotAsked,
        )
        val modules = CoreDILibrary().getModules() + UIDILibrary().getModules() + consent.getModules()
        val sharedPreferences: SharedPreferences = newSharedPreferences()
        val getRemoteParamUseCase: GetRemoteParamUseCase = mockk(relaxed = true)
        return koinApplication {
            androidContext(RuntimeEnvironment.getApplication())
            modules(
                modules.map { module -> module.get() } + module {
                    single { sharedPreferences }
                    single { getRemoteParamUseCase }
                    repository?.let { single { it } }
                },
            )
        }.koin.also { koin = it }
    }

    private companion object {
        const val URL = "https://example.com/privacy"
    }
}
