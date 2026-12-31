package com.raxdenstudios.platform.billing.di.modules

import com.raxdenstudios.commons.preferences.userDefaultsKeyValueStore
import com.raxdenstudios.platform.billing.BillingConfig
import com.raxdenstudios.platform.billing.data.datasource.local.EntitlementLocalDataSource
import com.raxdenstudios.platform.billing.data.datasource.local.EntitlementLocalDataSourceImpl
import org.koin.core.module.Module

// There is no PremiumStoreGateway on iOS yet (StoreKit), so config has no use here and the use cases do not resolve.
internal actual fun Module.platformDefinitions(
    config: BillingConfig,
) {
    single<EntitlementLocalDataSource> {
        EntitlementLocalDataSourceImpl(
            keyValueStore = userDefaultsKeyValueStore(name = EntitlementLocalDataSource.PREFERENCES_NAME),
            dispatcherProvider = get(),
        )
    }
}
