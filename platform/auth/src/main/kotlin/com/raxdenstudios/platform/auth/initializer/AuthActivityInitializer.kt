package com.raxdenstudios.platform.auth.initializer

import android.app.Activity
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.startup.Initializer
import com.raxdenstudios.commons.android.ext.registerActivityLifecycleCallbacksOnApplication
import com.raxdenstudios.commons.android.util.ActivityLifecycleCallbacksAdapter
import com.raxdenstudios.platform.auth.activity.AuthActivityBinder
import org.koin.core.context.GlobalContext
import timber.log.Timber

/**
 * androidx.startup initializer that attaches every resumed [ComponentActivity] to the internal `AuthActivityBinder`
 * bound by `AuthDILibrary`, so the Google account picker has an activity to open on. It is the only way to attach
 * the activity: apps that use the sign-in must enable it. Other activities (for example the hidden activities of
 * Credential Manager on Android 13 and lower) are skipped.
 *
 * It attaches in `onActivityResumed`, not in `onActivityCreated`: the Google account picker only needs the resumed
 * activity, and when a second activity is opened and then closed, the first one is attached again when it comes back
 * to the front. Attaching the activity that is already attached does nothing.
 *
 * ## Koin
 *
 * [create] only registers the activity lifecycle callbacks, so [dependencies] is empty and this works whoever
 * starts Koin. The binder is looked up in Koin on every resume, never cached: while Koin is not started or
 * no binder is bound (the app did not load `AuthDILibrary`, for example in a build without a Google web client id),
 * this initializer does nothing and never throws; it logs one Timber warning, on the first resume without a binder,
 * so a missing `AuthDILibrary` does not go unnoticed. It starts working as soon as `AuthDILibrary` is loaded, even
 * when that happens later. The manifest entry can stay in every build, at the cost of that warning, or be removed
 * in builds without Google sign-in.
 *
 * ## Setup
 *
 * Opt-in: the library manifest does not declare it. Enable it from the app manifest, inside the androidx.startup
 * provider:
 *
 * ```xml
 * <meta-data
 *     android:name="com.raxdenstudios.platform.auth.initializer.AuthActivityInitializer"
 *     android:value="androidx.startup" />
 * ```
 */
class AuthActivityInitializer : Initializer<Unit> {

    /** Whether the missing binder was already logged; read and written only on the main thread by the callbacks. */
    private var missingBinderWarned = false

    override fun create(
        context: Context,
    ) {
        context.registerActivityLifecycleCallbacksOnApplication(AuthActivityCallbacks())
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()

    private inner class AuthActivityCallbacks : ActivityLifecycleCallbacksAdapter() {

        override fun onActivityResumed(
            activity: Activity,
        ) {
            if (activity !is ComponentActivity) return
            val binder = GlobalContext.getOrNull()?.getOrNull<AuthActivityBinder>()
            if (binder != null) {
                binder.attach(activity)
            } else if (!missingBinderWarned) {
                missingBinderWarned = true
                Timber.w(MISSING_BINDER)
            }
        }
    }

    private companion object {
        const val MISSING_BINDER = "AuthActivityInitializer: no AuthActivityBinder in Koin (Koin not started or " +
            "AuthDILibrary not loaded). Google sign-in fails with Failure.ResourceNotFound until AuthDILibrary is " +
            "loaded. The manifest entry can be removed in builds without Google sign-in."
    }
}
