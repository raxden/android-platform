package com.raxdenstudios.platform.billing.di.modules

import com.raxdenstudios.platform.billing.domain.GetPremiumLastSyncUseCase
import com.raxdenstudios.platform.billing.domain.GetPremiumLastSyncUseCaseImpl
import com.raxdenstudios.platform.billing.domain.GetPremiumOffersUseCase
import com.raxdenstudios.platform.billing.domain.GetPremiumOffersUseCaseImpl
import com.raxdenstudios.platform.billing.domain.ObserveBillingIssuesUseCase
import com.raxdenstudios.platform.billing.domain.ObserveBillingIssuesUseCaseImpl
import com.raxdenstudios.platform.billing.domain.ObserveIsPremiumUseCase
import com.raxdenstudios.platform.billing.domain.ObserveIsPremiumUseCaseImpl
import com.raxdenstudios.platform.billing.domain.ObservePremiumOwnershipUseCase
import com.raxdenstudios.platform.billing.domain.ObservePremiumOwnershipUseCaseImpl
import com.raxdenstudios.platform.billing.domain.ObservePremiumPurchaseInProgressUseCase
import com.raxdenstudios.platform.billing.domain.ObservePremiumPurchaseInProgressUseCaseImpl
import com.raxdenstudios.platform.billing.domain.ObservePremiumUseCase
import com.raxdenstudios.platform.billing.domain.ObservePremiumUseCaseImpl
import com.raxdenstudios.platform.billing.domain.ObservePurchaseUpdatesUseCase
import com.raxdenstudios.platform.billing.domain.ObservePurchaseUpdatesUseCaseImpl
import com.raxdenstudios.platform.billing.domain.PremiumSyncLock
import com.raxdenstudios.platform.billing.domain.PurchasePremiumUseCase
import com.raxdenstudios.platform.billing.domain.PurchasePremiumUseCaseImpl
import com.raxdenstudios.platform.billing.domain.RestorePurchasesUseCase
import com.raxdenstudios.platform.billing.domain.RestorePurchasesUseCaseImpl
import com.raxdenstudios.platform.billing.domain.SyncPurchasesUseCase
import com.raxdenstudios.platform.billing.domain.SyncPurchasesUseCaseImpl
import com.raxdenstudios.platform.core.di.DIModule
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal class BillingDomainDIModule : DIModule {

    override fun get(): Module = module {
        factoryOf(::ObservePremiumUseCaseImpl) bind ObservePremiumUseCase::class
        factoryOf(::ObserveIsPremiumUseCaseImpl) bind ObserveIsPremiumUseCase::class
        factoryOf(::ObservePremiumOwnershipUseCaseImpl) bind ObservePremiumOwnershipUseCase::class
        factoryOf(::ObservePremiumPurchaseInProgressUseCaseImpl) bind ObservePremiumPurchaseInProgressUseCase::class
        factoryOf(::ObservePurchaseUpdatesUseCaseImpl) bind ObservePurchaseUpdatesUseCase::class
        factoryOf(::ObserveBillingIssuesUseCaseImpl) bind ObserveBillingIssuesUseCase::class
        factoryOf(::GetPremiumOffersUseCaseImpl) bind GetPremiumOffersUseCase::class
        factoryOf(::GetPremiumLastSyncUseCaseImpl) bind GetPremiumLastSyncUseCase::class
        factoryOf(::PurchasePremiumUseCaseImpl) bind PurchasePremiumUseCase::class
        factoryOf(::RestorePurchasesUseCaseImpl) bind RestorePurchasesUseCase::class
        // Built by hand (not factoryOf) so every instance gets the process-wide PremiumSyncLock.
        factory<SyncPurchasesUseCase> {
            SyncPurchasesUseCaseImpl(premiumRepository = get(), syncLock = PremiumSyncLock)
        }
    }
}
