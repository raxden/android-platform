package com.raxdenstudios.platform.billing.di.modules

import com.raxdenstudios.platform.billing.BillingConfig
import com.raxdenstudios.platform.billing.data.datasource.local.BillingIssueLocalDataSource
import com.raxdenstudios.platform.billing.data.datasource.local.BillingIssueLocalDataSourceImpl
import com.raxdenstudios.platform.billing.data.datasource.local.PurchaseProgressLocalDataSource
import com.raxdenstudios.platform.billing.data.datasource.local.PurchaseProgressLocalDataSourceImpl
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.data.repository.PremiumRepositoryImpl
import com.raxdenstudios.platform.core.di.DIModule
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.time.Clock

internal class BillingDataDIModule(
    private val config: BillingConfig,
) : DIModule {

    // Singles: the purchase progress is one count for the whole process, and the issues are one stream.
    override fun get(): Module = module {
        single<PurchaseProgressLocalDataSource> { PurchaseProgressLocalDataSourceImpl() }
        single<BillingIssueLocalDataSource> { BillingIssueLocalDataSourceImpl() }
        // The clock is built here rather than resolved, so billing never takes or replaces a Clock of the app.
        factory<PremiumRepository> {
            PremiumRepositoryImpl(
                entitlementLocalDataSource = get(),
                purchaseProgressLocalDataSource = get(),
                billingIssueLocalDataSource = get(),
                storeGateway = get(),
                clock = Clock.System,
            )
        }
        platformDefinitions(config)
    }
}

/** Declares in this module the store and the file of the entitlement, which need an API of the platform. */
internal expect fun Module.platformDefinitions(
    config: BillingConfig,
)
