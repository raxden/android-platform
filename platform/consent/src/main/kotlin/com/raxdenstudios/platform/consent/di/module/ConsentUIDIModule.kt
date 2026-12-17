package com.raxdenstudios.platform.consent.di.module

import com.google.firebase.analytics.FirebaseAnalytics
import com.raxdenstudios.platform.consent.ui.consent.ConsentEventDelegate
import com.raxdenstudios.platform.consent.ui.consent.ConsentStateDelegate
import com.raxdenstudios.platform.consent.ui.consent.ConsentStateDelegateImpl
import com.raxdenstudios.platform.consent.ui.consent.ConsentTracker
import com.raxdenstudios.platform.consent.ui.consent.ConsentTrackerImpl
import com.raxdenstudios.platform.consent.ui.consent.ConsentViewModel
import com.raxdenstudios.platform.consent.ui.gate.ConsentGateViewModel
import com.raxdenstudios.platform.consent.ui.settings.ConsentSettingsStateDelegate
import com.raxdenstudios.platform.consent.ui.settings.ConsentSettingsStateDelegateImpl
import com.raxdenstudios.platform.consent.ui.settings.ConsentSettingsViewModel
import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.ui.EventDelegateImpl
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal class ConsentUIDIModule(
    private val privacyPolicyUrl: String,
) : DIModule {

    override fun get(): Module = module {
        consent()
        viewModelOf(::ConsentGateViewModel)
        settings()
    }

    private fun Module.consent() {
        factory<ConsentTracker> { ConsentTrackerImpl(FirebaseAnalytics.getInstance(androidContext())) }
        factoryOf(::ConsentStateDelegateImpl) bind ConsentStateDelegate::class
        factory<ConsentEventDelegate> { EventDelegateImpl() }
        viewModel {
            ConsentViewModel(
                privacyPolicyUrl = privacyPolicyUrl,
                getConsentOptionsUseCase = get(),
                saveConsentUseCase = get(),
                stringProvider = get(),
                tracker = get(),
                stateDelegate = get(),
                eventDelegate = get(),
            )
        }
    }

    private fun Module.settings() {
        factoryOf(::ConsentSettingsStateDelegateImpl) bind ConsentSettingsStateDelegate::class
        viewModelOf(::ConsentSettingsViewModel)
    }
}
