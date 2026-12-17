package com.raxdenstudios.platform.device.modal

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.raxdenstudios.platform.ui.theme.ThemeProvider
import kotlinx.coroutines.CompletableDeferred

/**
 * Shows a Compose modal (a bottom sheet, a dialog) over an activity from code without its own
 * `setContent`, and suspends until it is answered.
 *
 * The modal is hosted on a standalone [ComposeView] attached to the activity content view and wrapped
 * in [themeProvider], so it follows the app palette and light/dark preference instead of the stock
 * Material 3 color scheme. Its answer is bridged into a [CompletableDeferred] that a
 * [DefaultLifecycleObserver] also completes when the activity is destroyed, so the suspended caller
 * never waits forever on a modal that can no longer be answered.
 *
 * The modal's window lifecycle is bound to composition disposal: a Compose modal keeps its dialog
 * window attached until it leaves the composition, so [show] disposes the composition before removing
 * the view. The [ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed] strategy alone would not
 * dispose on view removal and would leave the window blocking the activity.
 */
internal class ActivityModalHost(
    private val themeProvider: ThemeProvider,
) {

    /**
     * Shows [content] on [activity] and suspends until it calls the function it receives with the
     * answer. Only the first answer counts. Returns [onDestroyAnswer] when the activity is destroyed
     * first, a configuration change included.
     *
     * The modal is torn down before returning and also when attaching it fails or the awaiting coroutine
     * is cancelled, so it can never linger as an invisible overlay blocking the activity.
     *
     * Must be called on the main thread.
     */
    suspend fun <T> show(
        activity: ComponentActivity,
        onDestroyAnswer: T,
        content: @Composable (answer: (T) -> Unit) -> Unit,
    ): T {
        val deferred = CompletableDeferred<T>()
        val composeView = buildComposeView(activity) { content { answer -> deferred.complete(answer) } }
        val observer = onDestroyObserver { deferred.complete(onDestroyAnswer) }
        return try {
            activity.lifecycle.addObserver(observer)
            attach(activity, composeView)
            deferred.await()
        } finally {
            activity.lifecycle.removeObserver(observer)
            detach(activity, composeView)
        }
    }

    private fun buildComposeView(
        activity: ComponentActivity,
        content: @Composable () -> Unit,
    ): ComposeView = ComposeView(activity).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent { themeProvider.Apply(content) }
    }

    private fun attach(
        activity: ComponentActivity,
        composeView: ComposeView,
    ) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content)
        content.addView(
            composeView,
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
    }

    /**
     * The composition must be disposed before the view is removed: the chosen strategy only
     * disposes on lifecycle destruction, so without this the modal's window would outlive the
     * modal and keep intercepting touches over the activity.
     */
    private fun detach(
        activity: ComponentActivity,
        composeView: ComposeView,
    ) {
        composeView.disposeComposition()
        // Null-safe: without a content view attach() failed, and that error must not be replaced here.
        val content: ViewGroup? = activity.findViewById(android.R.id.content)
        content?.removeView(composeView)
    }

    private fun onDestroyObserver(
        onDestroyed: () -> Unit,
    ): DefaultLifecycleObserver = object : DefaultLifecycleObserver {
        override fun onDestroy(
            owner: LifecycleOwner,
        ) {
            onDestroyed()
        }
    }
}
