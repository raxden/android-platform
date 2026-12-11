package com.raxdenstudios.platform.auth.activity

import androidx.activity.ComponentActivity
import androidx.annotation.MainThread

/**
 * Internal bridge between [com.raxdenstudios.platform.auth.initializer.AuthActivityInitializer] and the Google
 * credential data source. The Google account picker of Credential Manager opens on top of an activity, so the library
 * needs the resumed one; the initializer, its only caller, attaches every resumed [ComponentActivity], and the use
 * cases never take an activity: a ViewModel can sign in without holding one. Sign-in and reauthentication fail with
 * `Failure.ResourceNotFound` while no attached activity is resumed.
 */
internal interface AuthActivityBinder {

    /**
     * Binds the library to [activity], called on every `onResume` so the activity in front is always the attached
     * one; attaching the activity that is already attached does nothing. The activity is held weakly and released
     * when it is destroyed. A new activity replaces the previous one, and the previous one is attached again when it
     * is resumed.
     */
    @MainThread
    fun attach(
        activity: ComponentActivity,
    )
}
