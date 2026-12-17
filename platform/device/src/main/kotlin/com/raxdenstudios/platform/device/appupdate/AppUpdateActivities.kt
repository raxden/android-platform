package com.raxdenstudios.platform.device.appupdate

import androidx.activity.ComponentActivity
import androidx.annotation.MainThread
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * The activity on screen among the ones attached to `InAppUpdate`. It is let go when it pauses, so no destroyed
 * activity is kept. It must be a singleton.
 */
@MainThread
internal class AppUpdateActivities : DefaultLifecycleObserver {

    private val resumed = MutableStateFlow<ComponentActivity?>(null)

    fun attach(
        activity: ComponentActivity,
    ) {
        activity.lifecycle.addObserver(this)
    }

    override fun onResume(
        owner: LifecycleOwner,
    ) {
        resumed.value = owner as? ComponentActivity
    }

    override fun onPause(
        owner: LifecycleOwner,
    ) {
        if (resumed.value === owner) resumed.value = null
    }

    /** Whether an attached activity is on screen now. */
    fun hasResumed(): Boolean = resumed.value != null

    /** The activity on screen. Suspends until there is one. */
    suspend fun awaitResumed(): ComponentActivity = observeResumed().first()

    /** Emits the activity on screen now, if any, and then one each time an activity resumes. */
    fun observeResumed(): Flow<ComponentActivity> = resumed.filterNotNull()
}
