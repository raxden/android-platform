package com.raxdenstudios.platform.cloudsync.di.modules

import com.raxdenstudios.platform.cloudsync.CloudSyncConfig
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudPayloadLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudPayloadLocalDataSourceImpl
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSyncStatusLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSyncStatusLocalDataSourceImpl
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepositoryImpl
import com.raxdenstudios.platform.cloudsync.data.repository.CloudDocumentRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudDocumentRepositoryImpl
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepositoryImpl
import com.raxdenstudios.platform.cloudsync.data.repository.RemoteCloudSaveRepository
import com.raxdenstudios.platform.cloudsync.data.repository.RemoteCloudSaveRepositoryImpl
import com.raxdenstudios.platform.core.di.DIModule
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal class CloudSyncDataDIModule(
    private val config: CloudSyncConfig,
) : DIModule {

    override fun get(): Module = module {
        // A single: it holds the sync lock and the events of the whole process.
        singleOf(::CloudSyncStatusLocalDataSourceImpl) bind CloudSyncStatusLocalDataSource::class
        factoryOf(::CloudPayloadLocalDataSourceImpl) bind CloudPayloadLocalDataSource::class
        factoryOf(::CloudAccountRepositoryImpl) bind CloudAccountRepository::class
        factoryOf(::CloudDocumentRepositoryImpl) bind CloudDocumentRepository::class
        factoryOf(::RemoteCloudSaveRepositoryImpl) bind RemoteCloudSaveRepository::class
        factoryOf(::CloudSyncStateRepositoryImpl) bind CloudSyncStateRepository::class
        platformDefinitions(config)
    }
}

/** Declares in this module what needs an API of the platform: the session, the network, the files and the upload. */
internal expect fun Module.platformDefinitions(
    config: CloudSyncConfig,
)
