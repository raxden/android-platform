package com.raxdenstudios.platform.cloudsync.di.modules

import com.raxdenstudios.commons.preferences.userDefaultsKeyValueStore
import com.raxdenstudios.platform.cloudsync.CloudSyncConfig
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudDeviceIdLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudDeviceIdLocalDataSourceImpl
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSyncLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSyncLocalDataSourceImpl
import org.koin.core.module.Module

// There is no session, network, gzip, backup or background upload on iOS yet, so config has no use here and the use
// cases do not resolve.
internal actual fun Module.platformDefinitions(
    config: CloudSyncConfig,
) {
    single<CloudSyncLocalDataSource> {
        CloudSyncLocalDataSourceImpl(
            keyValueStore = userDefaultsKeyValueStore(name = CloudSyncLocalDataSource.PREFERENCES_NAME),
            dispatcherProvider = get(),
        )
    }
    single<CloudDeviceIdLocalDataSource> {
        CloudDeviceIdLocalDataSourceImpl(
            keyValueStore = userDefaultsKeyValueStore(name = CloudDeviceIdLocalDataSource.PREFERENCES_NAME),
            dispatcherProvider = get(),
        )
    }
}
