package com.raxdenstudios.platform.billing.di.modules

import android.content.Context
import com.raxdenstudios.commons.preferences.asKeyValueStore
import com.raxdenstudios.platform.billing.BillingConfig
import com.raxdenstudios.platform.billing.activity.BillingActivityBinder
import com.raxdenstudios.platform.billing.activity.BillingActivityBinderImpl
import com.raxdenstudios.platform.billing.activity.BillingActivityProvider
import com.raxdenstudios.platform.billing.data.datasource.local.EntitlementLocalDataSource
import com.raxdenstudios.platform.billing.data.datasource.local.EntitlementLocalDataSourceImpl
import com.raxdenstudios.platform.billing.data.datasource.remote.BillingParamsFactory
import com.raxdenstudios.platform.billing.data.datasource.remote.BillingParamsFactoryImpl
import com.raxdenstudios.platform.billing.data.datasource.remote.PlayStoreGateway
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.BillingFailureMapper
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.BillingFailureMapperImpl
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.PremiumOfferDataMapper
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.PremiumOfferDataMapperImpl
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.StorePurchaseDataMapper
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.StorePurchaseDataMapperImpl
import com.raxdenstudios.platform.billing.data.security.PurchaseSignatureVerifier
import com.raxdenstudios.platform.billing.data.security.PurchaseSignatureVerifierImpl
import com.raxdenstudios.platform.billing.redeem.RedeemCodeIntentFactory
import com.raxdenstudios.platform.billing.redeem.RedeemCodeIntentFactoryImpl
import com.raxdenstudios.platform.billing.store.PremiumStoreGateway
import com.raxdenstudios.platform.billing.store.playStoreQualifier
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind

// Singles: the activity holder is shared by the binder (attached by the app) and the Play gateway; the Play gateway
// owns the one BillingClient and its connection; the entitlement source holds the mirror; the verifier keeps the
// decoded key.
internal actual fun Module.platformDefinitions(
    config: BillingConfig,
) {
    single { BillingActivityBinderImpl() }
    single<BillingActivityBinder> { get<BillingActivityBinderImpl>() }
    single<BillingActivityProvider> { get<BillingActivityBinderImpl>() }
    single<PurchaseSignatureVerifier> {
        PurchaseSignatureVerifierImpl(
            licenseKey = config.licenseKey,
            allowUnverifiedPurchases = config.allowUnverifiedPurchases,
        )
    }
    factory<BillingParamsFactory> { BillingParamsFactoryImpl(productIds = config.productIds) }
    factory<StorePurchaseDataMapper> {
        StorePurchaseDataMapperImpl(productIds = config.productIds, signatureVerifier = get())
    }
    factoryOf(::PremiumOfferDataMapperImpl) bind PremiumOfferDataMapper::class
    factoryOf(::BillingFailureMapperImpl) bind BillingFailureMapper::class
    single<PremiumStoreGateway>(playStoreQualifier) {
        PlayStoreGateway(
            context = androidContext(),
            activityProvider = get(),
            paramsFactory = get(),
            signatureVerifier = get(),
            purchaseDataMapper = get(),
            offerDataMapper = get(),
            failureMapper = get(),
            dispatcherProvider = get(),
        )
    }
    // The store the library uses. An app replaces this one, and still reaches Google Play with playStoreQualifier.
    single<PremiumStoreGateway> { get(playStoreQualifier) }
    // The file is opened here, and never bound as a KeyValueStore: another module would take it for its own.
    single<EntitlementLocalDataSource> {
        EntitlementLocalDataSourceImpl(
            keyValueStore = androidContext().getSharedPreferences(
                EntitlementLocalDataSource.PREFERENCES_NAME,
                Context.MODE_PRIVATE,
            ).asKeyValueStore(),
            dispatcherProvider = get(),
        )
    }
    factoryOf(::RedeemCodeIntentFactoryImpl) bind RedeemCodeIntentFactory::class
}
