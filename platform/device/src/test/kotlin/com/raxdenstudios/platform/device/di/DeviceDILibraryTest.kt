package com.raxdenstudios.platform.device.di

import android.content.pm.ApplicationInfo
import androidx.compose.material3.Text
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.raxdenstudios.platform.core.di.CoreDILibrary
import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.device.di.modules.DeviceDIDataModule
import com.raxdenstudios.platform.device.domain.usecase.GetAppUpdateRequirementUseCase
import com.raxdenstudios.platform.device.domain.usecase.RequestAppUpdateUseCase
import com.raxdenstudios.platform.device.inapp.InAppUpdate
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Resolves the update use case through the real modules. Firebase is the only mocked piece, and the app is debuggable
 * so the in-app update is the debug one and Play is not reached.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class DeviceDILibraryTest {

    private var koin: Koin? = null

    @Before
    fun setUp() {
        mockkStatic(FirebaseAnalytics::class)
        every { FirebaseAnalytics.getInstance(any()) } returns mockk(relaxed = true)
        mockkStatic(FirebaseRemoteConfig::class)
        every { FirebaseRemoteConfig.getInstance() } returns mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        koin?.close()
        unmockkAll()
    }

    @Test
    fun `Given the core and device libraries When resolving RequestAppUpdateUseCase Then it is provided`() {
        val koin = startKoin(DeviceDILibrary())

        assertThat(koin.get<RequestAppUpdateUseCase>()).isNotNull()
    }

    @Test
    fun `Given a custom illustration When resolving RequestAppUpdateUseCase Then it is provided`() {
        val koin = startKoin(DeviceDILibrary(appUpdateIllustration = { Text("custom") }))

        assertThat(koin.get<RequestAppUpdateUseCase>()).isNotNull()
    }

    @Test
    fun `Given the device library When resolving RequestAppUpdateUseCase twice Then it is the same instance`() {
        val koin = startKoin(DeviceDILibrary())

        assertThat(koin.get<RequestAppUpdateUseCase>()).isSameInstanceAs(koin.get<RequestAppUpdateUseCase>())
    }

    @Test
    fun `Given only the data module When resolving InAppUpdate and the requirement use case Then both are provided`() {
        val koin = startKoin(DeviceDIDataModule())

        assertThat(koin.get<InAppUpdate>()).isNotNull()
        assertThat(koin.get<GetAppUpdateRequirementUseCase>()).isNotNull()
    }

    private fun startKoin(
        library: DeviceDILibrary,
    ): Koin = startKoin(CoreDILibrary().getModules() + library.getModules())

    private fun startKoin(
        module: DIModule,
    ): Koin = startKoin(listOf(module))

    private fun startKoin(
        modules: List<DIModule>,
    ): Koin {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        context.applicationInfo.flags = context.applicationInfo.flags or ApplicationInfo.FLAG_DEBUGGABLE
        return koinApplication {
            androidContext(context)
            modules(modules.map { module -> module.get() })
        }.koin.also { koin = it }
    }
}
