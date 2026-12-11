package com.raxdenstudios.platform.auth.activity

import androidx.activity.ComponentActivity
import androidx.annotation.MainThread

/**
 * The Google account picker of Credential Manager opens on top of an activity, so this library needs the running
 * one. The app attaches every created [ComponentActivity], for example from
 * `Application.ActivityLifecycleCallbacks.onActivityCreated`, and the use cases never take an activity: a ViewModel
 * can sign in without holding one. Sign-in and reauthentication fail with `Failure.ResourceNotFound` while no
 * attached activity is resumed.
 *
 * ## Usage
 *
 * ```kotlin
 * override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
 *     if (activity is ComponentActivity) authActivityBinder.attach(activity)
 * }
 * ```
 */
interface AuthActivityBinder {

    /**
     * Binds the library to [activity]. Call it in `onCreate`, also after a recreation. The activity is held weakly
     * and released when it is destroyed; a new activity replaces the previous one, so the library expects a
     * single-activity app.
     */
    @MainThread
    fun attach(
        activity: ComponentActivity,
    )
}
