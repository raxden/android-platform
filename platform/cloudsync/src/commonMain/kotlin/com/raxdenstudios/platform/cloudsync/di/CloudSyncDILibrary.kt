package com.raxdenstudios.platform.cloudsync.di

import com.raxdenstudios.platform.cloudsync.CloudSyncConfig
import com.raxdenstudios.platform.cloudsync.di.modules.CloudSyncDataDIModule
import com.raxdenstudios.platform.cloudsync.di.modules.CloudSyncDomainDIModule
import com.raxdenstudios.platform.core.di.DILibrary
import com.raxdenstudios.platform.core.di.DIModule

/**
 * DI entry point of the cloud sync: one document per account, kept in line between the devices of the user and the API
 * of the app. It needs the `DispatcherProvider` bound by platform-core's `CoreDILibrary` and, when
 * [CloudSyncConfig.isAccountAvailable], the use cases of platform-auth's `AuthDILibrary`.
 *
 * **On iOS there is no network and no session yet, so the sync does not work there**: Koin fails when it creates a use
 * case.
 *
 * ## Setup
 *
 * The app binds its [com.raxdenstudios.platform.cloudsync.CloudSyncSwitch] and its
 * [com.raxdenstudios.platform.cloudsync.document.CloudDocumentStore], and loads the library:
 *
 * ```kotlin
 * override fun provideLibs(): List<DILibrary> = listOfNotNull(
 *     CoreDILibrary(),
 *     googleServerClientId?.let(::AuthDILibrary),
 *     CloudSyncDILibrary(
 *         CloudSyncConfig(
 *             baseUrl = "https://api.example.com/",
 *             isAccountAvailable = googleServerClientId != null,
 *         ),
 *     ),
 * )
 *
 * // In a module of the app
 * factoryOf(::RemoteConfigCloudSyncSwitch) bind CloudSyncSwitch::class
 * factoryOf(::NotesDocumentStore) bind CloudDocumentStore::class
 * ```
 *
 * The background upload also needs WorkManager to be started by Koin: `KoinDIApp` of platform-core does it, and the app
 * removes `WorkManagerInitializer` from its manifest. See the README of the module for this, the backup rules and when
 * to start each sync.
 *
 * ## Usage
 *
 * ```kotlin
 * syncCloudSaveUseCase(SyncCloudSaveUseCase.Params(CloudSyncTrigger.APP_OPEN))
 * ```
 */
class CloudSyncDILibrary(
    private val config: CloudSyncConfig,
) : DILibrary {

    override fun initialize() = Unit

    override fun getModules(): List<DIModule> = listOf(
        CloudSyncDataDIModule(config),
        CloudSyncDomainDIModule(config),
    )
}
