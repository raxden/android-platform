package com.raxdenstudios.platform.cloudsync.di.modules

import android.content.Context
import androidx.work.WorkManager
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.haroldadmin.cnradapter.NetworkResponseAdapterFactory
import com.raxdenstudios.commons.network.DefaultHttpClientFactory
import com.raxdenstudios.commons.preferences.KeyValueStore
import com.raxdenstudios.commons.preferences.asKeyValueStore
import com.raxdenstudios.platform.cloudsync.CloudSyncConfig
import com.raxdenstudios.platform.cloudsync.data.datasource.auth.CloudAuthDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.auth.PlatformAuthDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.auth.UnavailableCloudAuthDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.AppVersionLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.AppVersionLocalDataSourceImpl
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudDeviceIdLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudDeviceIdLocalDataSourceImpl
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSaveBackupLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSaveBackupLocalDataSourceImpl
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSaveCompressor
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSyncLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSyncLocalDataSourceImpl
import com.raxdenstudios.platform.cloudsync.data.datasource.local.GzipCloudSaveCompressor
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.CloudSaveRemoteDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.CloudSaveRemoteDataSourceImpl
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.mapper.CloudAccountDtoDataMapper
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.mapper.CloudAccountDtoDataMapperImpl
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.mapper.CloudSaveFailureMapper
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.mapper.CloudSaveFailureMapperImpl
import com.raxdenstudios.platform.cloudsync.data.executor.CloudSyncWorkExecutor
import com.raxdenstudios.platform.cloudsync.data.executor.CloudSyncWorkExecutorImpl
import com.raxdenstudios.platform.cloudsync.data.network.gateway.CloudSaveGateway
import com.raxdenstudios.platform.cloudsync.data.network.interceptor.CloudSaveAuthInterceptor
import com.raxdenstudios.platform.cloudsync.data.network.service.CloudSaveService
import com.raxdenstudios.platform.cloudsync.data.worker.CloudSyncWorker
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import org.koin.dsl.bind
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import timber.log.Timber

private const val CLOUD_SAVE_API = "cloud_save_api"
private const val LOG_TAG = "CloudSaveApi"

internal actual fun Module.platformDefinitions(
    config: CloudSyncConfig,
) {
    authDefinitions(isAccountAvailable = config.isAccountAvailable)
    networkDefinitions(baseUrl = config.baseUrl)
    localDefinitions()
    // Taken here and not bound: CoreDILibrary already binds WorkManager.
    factory<CloudSyncWorkExecutor> { CloudSyncWorkExecutorImpl(WorkManager.getInstance(androidContext())) }
    workerOf(::CloudSyncWorker)
}

/** The use cases of platform-auth exist only when the app loaded `AuthDILibrary`. */
private fun Module.authDefinitions(
    isAccountAvailable: Boolean,
) {
    if (isAccountAvailable) {
        factoryOf(::PlatformAuthDataSource) bind CloudAuthDataSource::class
    } else {
        factory<CloudAuthDataSource> { UnavailableCloudAuthDataSource }
    }
}

/**
 * The account API has its own HTTP client (named [CLOUD_SAVE_API]): the token interceptor, no HTTP cache (a stale
 * `GET /v1/save` would carry a stale version) and no automatic retry of a conditional `PUT`. The client the app shares
 * with platform-network is not used on purpose.
 */
private fun Module.networkDefinitions(
    baseUrl: String,
) {
    single<Gson>(named(CLOUD_SAVE_API)) { GsonBuilder().excludeFieldsWithoutExposeAnnotation().create() }
    single<OkHttpClient>(named(CLOUD_SAVE_API)) {
        DefaultHttpClientFactory(
            httpLoggingInterceptor = buildLoggingInterceptor(),
            interceptors = listOf(CloudSaveAuthInterceptor(get())),
            retryOnConnectionFailure = false,
        ).create()
    }
    single<Retrofit>(named(CLOUD_SAVE_API)) {
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(get(named(CLOUD_SAVE_API)))
            .addCallAdapterFactory(NetworkResponseAdapterFactory())
            .addConverterFactory(GsonConverterFactory.create(get<Gson>(named(CLOUD_SAVE_API))))
            .build()
    }
    factory<CloudSaveService> { get<Retrofit>(named(CLOUD_SAVE_API)).create(CloudSaveService::class.java) }
    factoryOf(::CloudSaveGateway)
    factoryOf(::CloudSaveFailureMapperImpl) bind CloudSaveFailureMapper::class
    factoryOf(::CloudAccountDtoDataMapperImpl) bind CloudAccountDtoDataMapper::class
    factoryOf(::CloudSaveRemoteDataSourceImpl) bind CloudSaveRemoteDataSource::class
}

private fun Module.localDefinitions() {
    // Singles: the record holds its mirror and its lock; the device id the lock that creates only one.
    single<CloudSyncLocalDataSource> {
        CloudSyncLocalDataSourceImpl(
            keyValueStore = openKeyValueStore(CloudSyncLocalDataSource.PREFERENCES_NAME),
            dispatcherProvider = get(),
        )
    }
    single<CloudDeviceIdLocalDataSource> {
        CloudDeviceIdLocalDataSourceImpl(
            keyValueStore = openKeyValueStore(CloudDeviceIdLocalDataSource.PREFERENCES_NAME),
            dispatcherProvider = get(),
        )
    }
    factory<CloudSaveBackupLocalDataSource> {
        CloudSaveBackupLocalDataSourceImpl(directory = androidContext().filesDir, dispatcherProvider = get())
    }
    factory<AppVersionLocalDataSource> { AppVersionLocalDataSourceImpl(context = androidContext()) }
    factoryOf(::GzipCloudSaveCompressor) bind CloudSaveCompressor::class
}

/** The files are opened here, and never bound as a KeyValueStore: another module would take one for its own. */
private fun Scope.openKeyValueStore(
    name: String,
): KeyValueStore = androidContext().getSharedPreferences(name, Context.MODE_PRIVATE).asKeyValueStore()

/** Headers only, with the ID token redacted. */
private fun buildLoggingInterceptor(): HttpLoggingInterceptor =
    HttpLoggingInterceptor { message -> Timber.tag(LOG_TAG).d(message) }.apply {
        level = HttpLoggingInterceptor.Level.HEADERS
        redactHeader(CloudSaveAuthInterceptor.HEADER_AUTHORIZATION)
    }
