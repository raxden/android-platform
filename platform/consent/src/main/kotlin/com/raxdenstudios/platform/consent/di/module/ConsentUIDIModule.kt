package com.raxdenstudios.platform.consent.di.module

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import com.google.firebase.analytics.FirebaseAnalytics
import com.raxdenstudios.platform.consent.ui.consent.ConsentEventDelegate
import com.raxdenstudios.platform.consent.ui.consent.ConsentStateDelegate
import com.raxdenstudios.platform.consent.ui.consent.ConsentStateDelegateImpl
import com.raxdenstudios.platform.consent.ui.consent.ConsentTracker
import com.raxdenstudios.platform.consent.ui.consent.ConsentTrackerImpl
import com.raxdenstudios.platform.consent.ui.consent.ConsentViewModel
import com.raxdenstudios.platform.consent.ui.prompt.ConsentActivities
import com.raxdenstudios.platform.consent.ui.prompt.ConsentPrompt
import com.raxdenstudios.platform.consent.ui.prompt.ConsentPromptImpl
import com.raxdenstudios.platform.consent.ui.settings.ConsentSettingsStateDelegate
import com.raxdenstudios.platform.consent.ui.settings.ConsentSettingsStateDelegateImpl
import com.raxdenstudios.platform.consent.ui.settings.ConsentSettingsViewModel
import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.ui.EventDelegateImpl
import com.raxdenstudios.platform.ui.theme.DefaultThemeProvider
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal class ConsentUIDIModule(
    private val privacyPolicyUrl: String,
    private val canShowOver: (ComponentActivity) -> Boolean,
    private val illustration: @Composable () -> Unit,
) : DIModule {

    override fun get(): Module = module {
        consent()
        prompt()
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

    private fun Module.prompt() {
        singleOf(::ConsentActivities)
        factory<ConsentPrompt> {
            ConsentPromptImpl(
                activities = get(),
                canShowOver = canShowOver,
                illustration = illustration,
                themeProvider = getOrNull() ?: DefaultThemeProvider(),
            )
        }
    }

    private fun Module.settings() {
        factoryOf(::ConsentSettingsStateDelegateImpl) bind ConsentSettingsStateDelegate::class
        viewModelOf(::ConsentSettingsViewModel)
    }
}
