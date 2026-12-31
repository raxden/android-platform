package com.raxdenstudios.platform.billing.activity

import androidx.activity.ComponentActivity
import androidx.annotation.MainThread
import com.raxdenstudios.commons.android.ActivityHolder

/**
 * Google Play opens its purchase sheet from an activity, so the library needs the one on screen. The app attaches every
 * [ComponentActivity] when it is resumed and detaches it when it is paused, so only the activity in the foreground is
 * ever held. Without an activity, a purchase fails with `Failure.ResourceNotFound`.
 *
 * ## Usage
 *
 * ```kotlin
 * // In an Application.ActivityLifecycleCallbacks
 * override fun onActivityResumed(activity: Activity) {
 *     if (activity is ComponentActivity) billingActivityBinder.attach(activity)
 * }
 *
 * override fun onActivityPaused(activity: Activity) {
 *     if (activity is ComponentActivity) billingActivityBinder.detach(activity)
 * }
 * ```
 */
interface BillingActivityBinder {

    /** Holds [activity] (weakly) as the one the purchase sheet opens from. Call it in `onResume`. */
    @MainThread
    fun attach(
        activity: ComponentActivity,
    )

    /** Releases [activity] if it is the one held. Call it in `onPause`. */
    @MainThread
    fun detach(
        activity: ComponentActivity,
    )
}

/**
 * The single holder of the foreground activity: the app writes it through [BillingActivityBinder] and the Google Play
 * gateway reads it through [BillingActivityProvider]. Bind it as a single instance shared by both interfaces.
 */
internal class BillingActivityBinderImpl :
    BillingActivityBinder,
    BillingActivityProvider {

    private val activityHolder = ActivityHolder()

    override fun attach(
        activity: ComponentActivity,
    ) {
        activityHolder.attach(activity)
    }

    override fun detach(
        activity: ComponentActivity,
    ) {
        activityHolder.detach(activity)
    }

    override fun foregroundActivity(): ComponentActivity? = activityHolder.activity
}
