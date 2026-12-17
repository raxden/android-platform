package com.raxdenstudios.platform.consent.di.module

import com.raxdenstudios.platform.consent.domain.ApplyConsentUseCase
import com.raxdenstudios.platform.consent.domain.ApplyConsentUseCaseImpl
import com.raxdenstudios.platform.consent.domain.GetConsentOptionsUseCase
import com.raxdenstudios.platform.consent.domain.GetConsentOptionsUseCaseImpl
import com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCase
import com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCaseImpl
import com.raxdenstudios.platform.consent.domain.RefreshConsentPolicyUseCase
import com.raxdenstudios.platform.consent.domain.RefreshConsentPolicyUseCaseImpl
import com.raxdenstudios.platform.consent.domain.RegisterConsentLaunchUseCase
import com.raxdenstudios.platform.consent.domain.RegisterConsentLaunchUseCaseImpl
import com.raxdenstudios.platform.consent.domain.RequestConsentUseCase
import com.raxdenstudios.platform.consent.domain.RequestConsentUseCaseImpl
import com.raxdenstudios.platform.consent.domain.ResolveConsentRequirementUseCase
import com.raxdenstudios.platform.consent.domain.ResolveConsentRequirementUseCaseImpl
import com.raxdenstudios.platform.consent.domain.SaveConsentUseCase
import com.raxdenstudios.platform.consent.domain.SaveConsentUseCaseImpl
import com.raxdenstudios.platform.core.di.DIModule
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal class ConsentDomainDIModule(
    private val collectsWhenNotAsked: Boolean,
) : DIModule {

    override fun get(): Module = module {
        factoryOf(::ApplyConsentUseCaseImpl) bind ApplyConsentUseCase::class
        factoryOf(::GetConsentOptionsUseCaseImpl) bind GetConsentOptionsUseCase::class
        factoryOf(::ObserveConsentStateUseCaseImpl) bind ObserveConsentStateUseCase::class
        factoryOf(::RefreshConsentPolicyUseCaseImpl) bind RefreshConsentPolicyUseCase::class
        factoryOf(::RegisterConsentLaunchUseCaseImpl) bind RegisterConsentLaunchUseCase::class
        single<RequestConsentUseCase> { RequestConsentUseCaseImpl(observeConsentStateUseCase = get(), prompt = get()) }
        factory<ResolveConsentRequirementUseCase> {
            ResolveConsentRequirementUseCaseImpl(repository = get(), collectsWhenNotAsked = collectsWhenNotAsked)
        }
        factoryOf(::SaveConsentUseCaseImpl) bind SaveConsentUseCase::class
    }
}
