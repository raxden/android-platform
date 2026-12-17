package com.raxdenstudios.platform.consent.di

import com.raxdenstudios.platform.consent.di.module.ConsentDataDIModule
import com.raxdenstudios.platform.consent.di.module.ConsentDomainDIModule
import com.raxdenstudios.platform.consent.di.module.ConsentUIDIModule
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
 * ```kotlin
 * ConsentGate(screenState = screenState) {
 *     NavHost(...)
 * }
 * ```
 *
 * @param privacyPolicyUrl web page with the privacy policy of the app, opened from the question.
 * @param isCrashReportingAvailable whether this build may send crash reports at all, once they are allowed. Pass it
 * from the build type of the app: a library `BuildConfig.DEBUG` is always `false` for apps.
 * @throws IllegalArgumentException if [privacyPolicyUrl] is blank.
 */
class ConsentDILibrary(
    private val privacyPolicyUrl: String,
    private val isCrashReportingAvailable: Boolean,
) : DILibrary {

    init {
        require(privacyPolicyUrl.isNotBlank()) { "privacyPolicyUrl must not be blank" }
    }

    override fun initialize() = Unit

    override fun getModules(): List<DIModule> = listOf(
        ConsentDataDIModule(isCrashReportingAvailable),
        ConsentDomainDIModule(),
        ConsentUIDIModule(privacyPolicyUrl),
    )
}
