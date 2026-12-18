package com.raxdenstudios.platform.whatsnew.ui.prompt

import androidx.activity.ComponentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * The activity on screen, reported by [com.raxdenstudios.platform.whatsnew.initializer.WhatsNewInitializer]. It is
 * let go when it pauses, so no destroyed activity is kept. It must be a singleton.
 */
internal class WhatsNewActivities {

    private val resumed = MutableStateFlow<ComponentActivity?>(null)

    /** Whether the activities are being reported. Without it, waiting for one would never end. */
    @Volatile
    var isTracking: Boolean = false
        private set

    fun startTracking() {
        isTracking = true
    }

    fun onResumed(
        activity: ComponentActivity,
    ) {
        resumed.value = activity
    }

    fun onPaused(
        activity: ComponentActivity,
    ) {
        resumed.compareAndSet(expect = activity, update = null)
    }

    /** The activity on screen. Suspends until there is one that [accepts] lets through. */
    suspend fun awaitResumed(
        accepts: (ComponentActivity) -> Boolean,
    ): ComponentActivity = resumed.filterNotNull().first(accepts)
}
