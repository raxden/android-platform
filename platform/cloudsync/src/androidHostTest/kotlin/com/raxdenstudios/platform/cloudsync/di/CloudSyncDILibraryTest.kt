package com.raxdenstudios.platform.cloudsync.di

import android.content.Context
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.gson.Gson
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.commons.preferences.KeyValueStore
import com.raxdenstudios.platform.auth.domain.GetIdTokenUseCase
import com.raxdenstudios.platform.auth.domain.ObserveAuthSessionUseCase
import com.raxdenstudios.platform.auth.domain.SignInReturningUserWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignInWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignOutUseCase
import com.raxdenstudios.platform.cloudsync.CloudSyncConfig
import com.raxdenstudios.platform.cloudsync.CloudSyncSwitch
import com.raxdenstudios.platform.cloudsync.data.datasource.auth.CloudAuthDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.auth.PlatformAuthDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.auth.UnavailableCloudAuthDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudDeviceIdLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSyncLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSyncStatusLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.executor.CloudSyncWorkExecutor
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudDocumentRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.data.repository.RemoteCloudSaveRepository
import com.raxdenstudios.platform.cloudsync.document.CloudDocumentStore
import com.raxdenstudios.platform.cloudsync.domain.DeleteCloudAccountUseCase
import com.raxdenstudios.platform.cloudsync.domain.DeleteCloudSaveUseCase
import com.raxdenstudios.platform.cloudsync.domain.GetCloudAccountInfoUseCase
import com.raxdenstudios.platform.cloudsync.domain.IsCloudSaveEnabledUseCase
import com.raxdenstudios.platform.cloudsync.domain.MarkCloudSaveDirtyUseCase
import com.raxdenstudios.platform.cloudsync.domain.ObserveCloudAccountUseCase
import com.raxdenstudios.platform.cloudsync.domain.ObserveCloudSyncEventsUseCase
import com.raxdenstudios.platform.cloudsync.domain.ResolveCloudSyncDecisionUseCase
import com.raxdenstudios.platform.cloudsync.domain.RestoreReturningUserUseCase
import com.raxdenstudios.platform.cloudsync.domain.ScheduleCloudSaveUploadUseCase
import com.raxdenstudios.platform.cloudsync.domain.SignInToCloudUseCase
import com.raxdenstudios.platform.cloudsync.domain.SignOutOfCloudUseCase
import com.raxdenstudios.platform.cloudsync.domain.SyncCloudSaveUseCase
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSignInHandler
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncEngine
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncRunner
import com.raxdenstudios.platform.cloudsync.domain.sync.DeletedCloudSaveHandler
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import kotlin.reflect.KClass
import kotlin.time.Clock

/**
 * The Koin graph of the library with the collaborators it needs from other libraries replaced by doubles, with
 * and without the Google account (platform-auth) available. Definitions are lazy, so each test resolves everything.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class CloudSyncDILibraryTest {

    private var koin: Koin? = null

    @After
    fun tearDown() {
        koin?.close()
    }

    @Test
    fun `Given the account is available When the graph is resolved Then every binding resolves`() {
        val koin = startKoin(isAccountAvailable = true)

        resolvableTypes.forEach { type -> assertNotNull(type.simpleName, koin.get<Any>(type)) }
    }

    @Test
    fun `Given the account is not available When the graph is resolved Then every binding resolves`() {
        val koin = startKoin(isAccountAvailable = false)

        resolvableTypes.forEach { type -> assertNotNull(type.simpleName, koin.get<Any>(type)) }
    }

    @Test
    fun `Given the account is available When the auth data source is resolved Then it is the platform-auth one`() {
        val koin = startKoin(isAccountAvailable = true)

        assertTrue(koin.get<CloudAuthDataSource>() is PlatformAuthDataSource)
    }

    @Test
    fun `Given the account is not available When the auth data source is resolved Then it is the stand-in`() {
        val koin = startKoin(isAccountAvailable = false)

        assertSame(UnavailableCloudAuthDataSource, koin.get<CloudAuthDataSource>())
    }

    @Test
    fun `Given the account is not available When the repository is asked Then it is not available`() {
        val koin = startKoin(isAccountAvailable = false)

        assertEquals(Answer.Success(false), koin.get<CloudAccountRepository>().isAvailable())
    }

    @Test
    fun `Given the local data sources When they are resolved twice Then they are the same instance`() {
        val koin = startKoin(isAccountAvailable = true)

        assertSame(koin.get<CloudSyncLocalDataSource>(), koin.get<CloudSyncLocalDataSource>())
        assertSame(koin.get<CloudDeviceIdLocalDataSource>(), koin.get<CloudDeviceIdLocalDataSource>())
        assertSame(koin.get<CloudSyncStatusLocalDataSource>(), koin.get<CloudSyncStatusLocalDataSource>())
    }

    @Test
    fun `Given types that the app or another library may bind When they are asked for Then this one has none`() {
        val koin = startKoin(isAccountAvailable = true)

        assertNull(koin.getOrNull<KeyValueStore>())
        assertNull(koin.getOrNull<Clock>())
        assertNull(koin.getOrNull<WorkManager>())
        assertNull(koin.getOrNull<OkHttpClient>())
        assertNull(koin.getOrNull<Retrofit>())
        assertNull(koin.getOrNull<Gson>())
    }

    private fun startKoin(
        isAccountAvailable: Boolean,
    ): Koin {
        val context: Context = RuntimeEnvironment.getApplication()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val platform = module {
            single<Context> { context }
            single<DispatcherProvider> { TestDispatcherProvider(UnconfinedTestDispatcher()) }
            single<CloudSyncSwitch> { mockk() }
            single<CloudDocumentStore> { mockk() }
        }
        val auth = module {
            single<ObserveAuthSessionUseCase> { mockk() }
            single<SignInWithGoogleUseCase> { mockk() }
            single<SignInReturningUserWithGoogleUseCase> { mockk() }
            single<SignOutUseCase> { mockk() }
            single<GetIdTokenUseCase> { mockk() }
        }
        val library = CloudSyncDILibrary(
            CloudSyncConfig("https://api.example.com/", isAccountAvailable = isAccountAvailable),
        )
        library.initialize()
        return koinApplication {
            modules(platform)
            if (isAccountAvailable) modules(auth)
            modules(library.getModules().map { it.get() })
        }.koin.also { koin = it }
    }

    private companion object {
        val resolvableTypes: List<KClass<*>> = listOf(
            CloudAuthDataSource::class,
            CloudDeviceIdLocalDataSource::class,
            CloudDocumentRepository::class,
            CloudAccountRepository::class,
            RemoteCloudSaveRepository::class,
            CloudSyncStateRepository::class,
            CloudSyncWorkExecutor::class,
            CloudSyncGuard::class,
            CloudSyncEngine::class,
            CloudSyncRunner::class,
            CloudSignInHandler::class,
            DeletedCloudSaveHandler::class,
            IsCloudSaveEnabledUseCase::class,
            ObserveCloudAccountUseCase::class,
            ObserveCloudSyncEventsUseCase::class,
            SyncCloudSaveUseCase::class,
            ResolveCloudSyncDecisionUseCase::class,
            SignInToCloudUseCase::class,
            RestoreReturningUserUseCase::class,
            SignOutOfCloudUseCase::class,
            DeleteCloudSaveUseCase::class,
            DeleteCloudAccountUseCase::class,
            MarkCloudSaveDirtyUseCase::class,
            ScheduleCloudSaveUploadUseCase::class,
            GetCloudAccountInfoUseCase::class,
        )
    }
}
