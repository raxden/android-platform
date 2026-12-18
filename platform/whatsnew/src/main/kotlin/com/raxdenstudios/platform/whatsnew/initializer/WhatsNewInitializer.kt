package com.raxdenstudios.platform.whatsnew.initializer

import android.app.Activity
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.startup.Initializer
import com.raxdenstudios.commons.android.ext.registerActivityLifecycleCallbacksOnApplication
import com.raxdenstudios.commons.android.util.ActivityLifecycleCallbacksAdapter
import com.raxdenstudios.platform.core.initializer.DIInitializer
import com.raxdenstudios.platform.whatsnew.ui.prompt.WhatsNewActivities
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * androidx.startup initializer that tells the what's new sheet which activity is on screen, so it can be drawn over
 * it and drawn again after the activity is recreated. Without it the sheet is never shown: launching it fails at
 * once.
 *
 * ## Setup
 *
 * Opt-in: the library manifest does not declare it. Enable it from the app manifest, inside the androidx.startup
 * provider. It starts Koin first ([DIInitializer]), so the app must load `WhatsNewDILibrary` and `CoreDILibrary`:
 *
 * ```xml
 * <meta-data
 *     android:name="com.raxdenstudios.platform.whatsnew.initializer.WhatsNewInitializer"
 *     android:value="androidx.startup" />
 * ```
 */
class WhatsNewInitializer :
    Initializer<Unit>,
    KoinComponent {

    private val whatsNewActivities: WhatsNewActivities by inject()

    override fun create(
        context: Context,
    ) {
        context.registerActivityLifecycleCallbacksOnApplication(WhatsNewCallbacks())
        whatsNewActivities.startTracking()
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        DIInitializer::class.java,
    )

    private inner class WhatsNewCallbacks : ActivityLifecycleCallbacksAdapter() {

        override fun onActivityResumed(
            activity: Activity,
        ) {
            if (activity is ComponentActivity) whatsNewActivities.onResumed(activity)
        }

        override fun onActivityPaused(
            activity: Activity,
        ) {
            if (activity is ComponentActivity) whatsNewActivities.onPaused(activity)
        }
    }
}
