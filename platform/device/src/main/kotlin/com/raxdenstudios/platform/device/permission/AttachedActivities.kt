package com.raxdenstudios.platform.device.permission

import androidx.activity.ComponentActivity
import androidx.annotation.MainThread
import androidx.lifecycle.Lifecycle
import java.lang.ref.WeakReference

/**
 * The activities attached to the `PermissionsManager`, so [PermissionRationalePrompt] can find the one
 * on screen.
 *
 * It keeps all of them and not only the last one: when the activity on top is closed, the one below is
 * on screen again without being attached again. They are held weakly, and collected or destroyed ones
 * are ignored and dropped on the next [attach], so nothing has to detach them.
 *
 * They are kept in attach order and the last one wins, the same order the commons `PermissionsManager`
 * uses to choose the activity of the system dialog.
 */
@MainThread
internal class AttachedActivities {

    private val references = mutableListOf<WeakReference<ComponentActivity>>()

    fun attach(
        activity: ComponentActivity,
    ) {
        references.removeAll { reference -> reference.get()?.isAlive() != true }
        if (references.none { reference -> reference.get() === activity }) references += WeakReference(activity)
    }

    /** Whether an attached activity is still alive, even in the background. */
    fun hasAlive(): Boolean = references.any { it.get()?.isAlive() == true }

    /** The most recently attached activity in the foreground, or `null` when there is none. */
    fun resumed(): ComponentActivity? = references.mapNotNull { it.get() }.lastOrNull { activity ->
        activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    }

    private fun ComponentActivity.isAlive(): Boolean = lifecycle.currentState != Lifecycle.State.DESTROYED
}
