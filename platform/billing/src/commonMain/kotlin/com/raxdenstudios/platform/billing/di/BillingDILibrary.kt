package com.raxdenstudios.platform.billing.di

import com.raxdenstudios.platform.billing.BillingConfig
import com.raxdenstudios.platform.billing.di.modules.BillingDataDIModule
import com.raxdenstudios.platform.billing.di.modules.BillingDomainDIModule
import com.raxdenstudios.platform.core.di.DILibrary
import com.raxdenstudios.platform.core.di.DIModule

/**
 * DI entry point of billing: the Premium use cases, the stored Premium and, on Android, Google Play, the
 * `BillingActivityBinder` the app attaches its activity to and the `RedeemCodeIntentFactory`. It needs the
 * `DispatcherProvider` bound by platform-core's `CoreDILibrary`. Every type it binds belongs to the library.
 *
 * **On iOS there is no store yet, so billing does not work there**: resolving a use case fails until something binds a
 * [com.raxdenstudios.platform.billing.store.PremiumStoreGateway].
 *
 * ## Setup
 *
 * Load it next to `CoreDILibrary`. [BillingConfig] fails here, at startup, when it has no products:
 *
 * ```kotlin
 * override fun provideLibs(): List<DILibrary> = listOf(
 *     CoreDILibrary(),
 *     BillingDILibrary(
 *         BillingConfig(
 *             productIds = setOf(ProductId("premium")),
 *             licenseKey = BuildConfig.PLAY_LICENSE_KEY,
 *             allowUnverifiedPurchases = BuildConfig.DEBUG,
 *         ),
 *     ),
 * )
 * ```
 *
 * The app also attaches its activity, runs the syncs and leaves the file of the library out of its backup: see the
 * README of the module.
 *
 * ## Usage
 *
 * ```kotlin
 * class PremiumViewModel(
 *     private val observePremium: ObservePremiumUseCase,
 *     private val purchasePremium: PurchasePremiumUseCase,
 * ) : ViewModel()
 * ```
 */
class BillingDILibrary(
    private val config: BillingConfig,
) : DILibrary {

    override fun initialize() = Unit

    override fun getModules(): List<DIModule> = listOf(
        BillingDataDIModule(config),
        BillingDomainDIModule(),
    )
}
