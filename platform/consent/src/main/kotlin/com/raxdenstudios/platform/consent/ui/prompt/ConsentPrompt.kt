package com.raxdenstudios.platform.consent.ui.prompt

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.core.view.children
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.ui.modal.ActivityModalHost
import com.raxdenstudios.platform.ui.theme.ThemeProvider
import timber.log.Timber

/** The data consent question, shown over the activity on screen. Must be used on the main thread. */
internal interface ConsentPrompt {

    /**
     * Shows the question and keeps it on screen until the caller is cancelled: the answer is saved by the question
     * itself. It waits until an activity that may show it is on screen, and moves to the new one when the activity
     * is created again, for example after a rotation.
     *
     * It only returns when the question cannot be shown, for example because `ConsentInitializer` is not declared.
     */
    suspend fun show(): Answer.Failure<Failure>
}

internal class ConsentPromptImpl(
    private val activities: ConsentActivities,
    private val canShowOver: (ComponentActivity) -> Boolean,
    private val illustration: @Composable () -> Unit,
    themeProvider: ThemeProvider,
) : ConsentPrompt {

    private val modalHost = ActivityModalHost(themeProvider)

    override suspend fun show(): Answer.Failure<Failure> {
        if (!activities.isTracking) {
            Timber.e("The consent question cannot be shown: ${notTrackingFailure.message}")
            return Answer.Failure(notTrackingFailure)
        }
        while (true) {
            val answer = showUntilDestroyed()
            if (answer is Answer.Failure) return answer
        }
    }

    private suspend fun showUntilDestroyed(): Answer<Unit, Failure> = coRunCatching {
        val activity = activities.awaitResumed(canShowOver)
        hidingFromAccessibility(activity.contentViews()) {
            modalHost.show(activity, onDestroyAnswer = Unit) {
                ConsentPromptContent(
                    illustration = illustration,
                    onBack = { activity.moveTaskToBack(true) },
                )
            }
        }
    }.thenFailure { error -> Failure.Unknown("Consent question could not be shown: ${error.message}", error) }

    private fun ComponentActivity.contentViews(): List<View> =
        findViewById<ViewGroup>(android.R.id.content).children.toList()

    // The question shares the window with the app, so a screen reader could still reach what is behind it.
    private suspend fun hidingFromAccessibility(
        views: List<View>,
        block: suspend () -> Unit,
    ) {
        val previous = views.map { view -> view.importantForAccessibility }
        views.forEach { view -> view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS }
        try {
            block()
        } finally {
            views.forEachIndexed { index, view -> view.importantForAccessibility = previous[index] }
        }
    }

    private companion object {
        val notTrackingFailure: Failure = Failure.ResourceNotFound("ConsentInitializer is not declared")
    }
}
