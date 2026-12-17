package com.raxdenstudios.platform.device.appupdate

import androidx.activity.ComponentActivity
import com.raxdenstudios.platform.device.inapp.InAppUpdate

/**
 * [InAppUpdate] that also records every attached activity in [activities], so the update screens can be shown over the
 * one on screen. [delegate] registers itself as the lifecycle observer of the activity, so this wrapper needs no
 * lifecycle callbacks.
 */
internal class ActivityTrackingInAppUpdate(
    private val delegate: InAppUpdate,
    private val activities: AppUpdateActivities,
) : InAppUpdate by delegate {

    override fun attach(
        activity: ComponentActivity,
    ) {
        delegate.attach(activity)
        activities.attach(activity)
    }
}
