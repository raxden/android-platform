package com.raxdenstudios.platform.device.permission

import androidx.activity.ComponentActivity
import com.raxdenstudios.commons.permissions.PermissionsManager

/**
 * [PermissionsManager] that also records every attached activity in [attachedActivities], because the
 * commons manager does not expose them.
 *
 * Recording on [attach], and not in `PermissionsInitializer`, makes the rationale modal work wherever
 * the manager works, including apps that attach it themselves. [delegate] registers itself as the
 * lifecycle observer of the activity, so this wrapper needs no lifecycle callbacks.
 */
internal class ActivityTrackingPermissionsManager(
    private val delegate: PermissionsManager,
    private val attachedActivities: AttachedActivities,
) : PermissionsManager by delegate {

    override fun attach(
        activity: ComponentActivity,
    ) {
        attachedActivities.attach(activity)
        delegate.attach(activity)
    }
}
