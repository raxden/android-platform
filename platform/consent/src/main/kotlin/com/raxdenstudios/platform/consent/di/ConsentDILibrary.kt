package com.raxdenstudios.platform.consent.di

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import com.raxdenstudios.platform.consent.di.module.ConsentDataDIModule
import com.raxdenstudios.platform.consent.di.module.ConsentDomainDIModule
import com.raxdenstudios.platform.consent.di.module.ConsentUIDIModule
import com.raxdenstudios.platform.consent.ui.consent.view.ConsentIllustration
import com.raxdenstudios.platform.core.di.DILibrary
import com.raxdenstudios.platform.core.di.DIModule

/**
 * DI entry point of the data consent: it asks whether the app may use Firebase Analytics and Crashlytics where the
 * law needs it, saves the answer and turns both services on or off.
 *
 * The library manifest turns both services off. Without
 * [com.raxdenstudios.platform.consent.initializer.ConsentInitializer] nothing is ever collected.
 *
 * ## Setup
 *
 * 1. Register the library and its Remote Config parameters. The app must also load `CoreDILibrary` and `UIDILibrary`,
 * and bind its `SharedPreferences`:
 *
 * ```kotlin
 * override fun provideLibs(): List<DILibrary> = listOf(
 *     CoreDILibrary(),
 *     UIDILibrary(),
 *     FeatureFlagDILibrary(
 *         flags = AppFeatureFlag.entries,
 *         minimumFetchInterval = 12.hours,
 *         params = ConsentRemoteParams.all,
 *     ),
 *     ConsentDILibrary(
 *         privacyPolicyUrl = "https://example.com/privacy",
 *         isCrashReportingAvailable = !BuildConfig.DEBUG,
 *     ),
 * )
 * ```
 *
 * 2. Add the initializer to the androidx.startup provider of the app manifest:
 *
 * ```xml
 * <meta-data
 *     android:name="com.raxdenstudios.platform.consent.initializer.ConsentInitializer"
 *     android:value="androidx.startup" />
 * ```
 *
 * ## Usage
 *
 * Call [com.raxdenstudios.platform.consent.domain.RequestConsentUseCase] from the ViewModel of the first screen. The
 * question takes its colours from the `ThemeProvider` of Koin.
 *
 * @param privacyPolicyUrl web page with the privacy policy of the app, opened from the question.
 * @param isCrashReportingAvailable whether this build may send crash reports at all, once they are allowed. Pass it
 * from the build type of the app: a library `BuildConfig.DEBUG` is always `false` for apps.
 * @param collectsWhenNotAsked whether both services are on, also where the law asks for consent, for a user without an
 * answer while the question is turned off in Remote Config or its values have not arrived yet. `false` by default. With
 * `true` the app collects without permission there, so check it with a lawyer first. A saved "no" is always respected.
 * @param canShowOver whether the question may cover an activity; every activity by default. An app with an activity
 * that must never be covered, such as an alarm that rings, must return `false` for it: the question waits for another
 * one. If no activity is ever accepted, the question never appears and `RequestConsentUseCase` does not return.
 * @param illustration picture above the title of the question; a muted shield by default.
 * @throws IllegalArgumentException if [privacyPolicyUrl] is blank.
 */
class ConsentDILibrary(
    private val privacyPolicyUrl: String,
    private val isCrashReportingAvailable: Boolean,
    private val collectsWhenNotAsked: Boolean = false,
    private val canShowOver: (ComponentActivity) -> Boolean = { true },
    private val illustration: @Composable () -> Unit = { ConsentIllustration() },
) : DILibrary {

    init {
        require(privacyPolicyUrl.isNotBlank()) { "privacyPolicyUrl must not be blank" }
    }

    override fun initialize() = Unit

    override fun getModules(): List<DIModule> = listOf(
        ConsentDataDIModule(isCrashReportingAvailable),
        ConsentDomainDIModule(collectsWhenNotAsked),
        ConsentUIDIModule(privacyPolicyUrl, canShowOver, illustration),
    )
}
