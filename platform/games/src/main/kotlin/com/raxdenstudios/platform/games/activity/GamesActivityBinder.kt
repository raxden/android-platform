package com.raxdenstudios.platform.games.activity

import androidx.activity.ComponentActivity
import androidx.annotation.MainThread

/**
 * Every Play Games Services v2 client is created from an `Activity`, so this library needs the running one. The app
 * attaches every created [ComponentActivity], for example from
 * `Application.ActivityLifecycleCallbacks.onActivityCreated`. Calls that need an activity fail with
 * `Failure.ResourceNotFound` until one is attached (see `ObserveGamesActivityAttachedUseCase`).
 *
 * ## Usage
 *
 * ```kotlin
 * override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
 *     if (activity is ComponentActivity) gamesActivityBinder.attach(activity)
 * }
 * ```
 */
interface GamesActivityBinder {

    /**
     * Binds Play Games to [activity]. Call it in `onCreate`, before the activity is STARTED (it registers the launcher
     * of the Play Games screens), also after a recreation. The activity is held weakly and released when it is
     * destroyed; a new activity replaces the previous one. That assumes a single-activity app: with two live
     * activities, the one attached last would own the launcher even after the other came back to the front.
     */
    @MainThread
    fun attach(
        activity: ComponentActivity,
    )
}
