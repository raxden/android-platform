package com.raxdenstudios.platform.whatsnew.di.module

import androidx.activity.ComponentActivity
import com.google.firebase.analytics.FirebaseAnalytics
import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.ui.theme.DefaultThemeProvider
import com.raxdenstudios.platform.whatsnew.ui.WhatsNewTracker
import com.raxdenstudios.platform.whatsnew.ui.WhatsNewTrackerImpl
import com.raxdenstudios.platform.whatsnew.ui.prompt.WhatsNewActivities
import com.raxdenstudios.platform.whatsnew.ui.prompt.WhatsNewPrompt
import com.raxdenstudios.platform.whatsnew.ui.prompt.WhatsNewPromptImpl
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

/** `FirebaseAnalytics` is not bound in Koin, so the library never clashes with an app binding of it. */
internal class WhatsNewUIDIModule(
    private val canShowOver: (ComponentActivity) -> Boolean,
) : DIModule {

    override fun get(): Module = module {
        factory<WhatsNewTracker> { WhatsNewTrackerImpl(FirebaseAnalytics.getInstance(androidContext())) }
        singleOf(::WhatsNewActivities)
        factory<WhatsNewPrompt> {
            WhatsNewPromptImpl(
                activities = get(),
                canShowOver = canShowOver,
                themeProvider = getOrNull() ?: DefaultThemeProvider(),
            )
        }
    }
}
