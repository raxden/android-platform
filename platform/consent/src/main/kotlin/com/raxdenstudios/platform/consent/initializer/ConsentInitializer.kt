package com.raxdenstudios.platform.consent.initializer

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.startup.Initializer
import com.raxdenstudios.commons.android.ext.registerActivityLifecycleCallbacksOnApplication
import com.raxdenstudios.commons.android.util.ActivityLifecycleCallbacksAdapter
import com.raxdenstudios.commons.core.ext.onFailure
import com.raxdenstudios.commons.coroutines.CoroutineScopeProvider
import com.raxdenstudios.platform.consent.domain.ApplyConsentUseCase
import com.raxdenstudios.platform.consent.domain.RefreshConsentPolicyUseCase
import com.raxdenstudios.platform.consent.domain.RegisterConsentLaunchUseCase
import com.raxdenstudios.platform.consent.ui.prompt.ConsentActivities
import com.raxdenstudios.platform.core.initializer.DIInitializer
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber

/**
 * androidx.startup initializer that turns analytics and crash reports on or off at every process start. Both are off
 * in the library manifest, so nothing is collected before this runs, nor when it fails, nor when the app forgets to
 * declare it.
 *
 * Applying the consent blocks on purpose: it only reads preferences and the country of the device, and the first
 * events of the process would be lost if collection was turned on after them. Then, in the background, it saves the
 * values of Remote Config for the next start.
 *
 * It also counts the launches of the app for `consent_show_on_launch`: one for each process that opens an activity. A
 * process started only by a notification, an alarm or a worker does not count.
 *
 * And it tells [com.raxdenstudios.platform.consent.domain.RequestConsentUseCase] which activity is on screen.
 *
 * ## Setup
 *
 * Opt-in: the library manifest does not declare it. Enable it from the app manifest, inside the androidx.startup
 * provider. It starts Koin first ([DIInitializer]), so the app must load
 * [com.raxdenstudios.platform.consent.di.ConsentDILibrary], `FeatureFlagDILibrary` and `CoreDILibrary`:
 *
 * ```xml
 * <meta-data
 *     android:name="com.raxdenstudios.platform.consent.initializer.ConsentInitializer"
 *     android:value="androidx.startup" />
 * ```
 *
 * An initializer of the app that sends events at startup must list this one in its dependencies.
 */
class ConsentInitializer :
    Initializer<Unit>,
    KoinComponent {

    private val applyConsentUseCase: ApplyConsentUseCase by inject()
    private val refreshConsentPolicyUseCase: RefreshConsentPolicyUseCase by inject()
    private val registerConsentLaunchUseCase: RegisterConsentLaunchUseCase by inject()
    private val coroutineScopeProvider: CoroutineScopeProvider by inject()
    private val consentActivities: ConsentActivities by inject()

    override fun create(
        context: Context,
    ) {
        applyConsent()
        refreshPolicy()
        context.registerActivityLifecycleCallbacksOnApplication(ConsentCallbacks())
        consentActivities.startTracking()
    }

    private fun applyConsent() {
        runBlocking { applyConsentUseCase(ApplyConsentUseCase.Params) }
            .onFailure { failure -> Timber.w("Unable to apply the data consent: ${failure.message}") }
    }

    private fun refreshPolicy() {
        coroutineScopeProvider.io.launch {
            refreshConsentPolicyUseCase(RefreshConsentPolicyUseCase.Params)
                .onFailure { failure -> Timber.w("Unable to refresh the consent policy: ${failure.message}") }
        }
    }

    private fun registerLaunch() {
        coroutineScopeProvider.io.launch {
            registerConsentLaunchUseCase(RegisterConsentLaunchUseCase.Params)
                .onFailure { failure -> Timber.w("Unable to count the launch of the app: ${failure.message}") }
        }
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        DIInitializer::class.java,
    )

    private inner class ConsentCallbacks : ActivityLifecycleCallbacksAdapter() {

        /** Whether this process was already counted; used only on the main thread by the callbacks. */
        private var isRegistered = false

        override fun onActivityCreated(
            activity: Activity,
            savedInstanceState: Bundle?,
        ) {
            if (isRegistered) return
            isRegistered = true
            registerLaunch()
        }

        override fun onActivityResumed(
            activity: Activity,
        ) {
            if (activity is ComponentActivity) consentActivities.onResumed(activity)
        }

        override fun onActivityPaused(
            activity: Activity,
        ) {
            if (activity is ComponentActivity) consentActivities.onPaused(activity)
        }
    }
}
