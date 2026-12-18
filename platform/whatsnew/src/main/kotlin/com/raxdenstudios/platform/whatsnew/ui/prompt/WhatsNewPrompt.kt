package com.raxdenstudios.platform.whatsnew.ui.prompt

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.children
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.ui.modal.ActivityModalHost
import com.raxdenstudios.platform.ui.theme.ThemeProvider
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewRelease
import com.raxdenstudios.platform.whatsnew.ui.sheet.WhatsNewCloseMethod
import com.raxdenstudios.platform.whatsnew.ui.sheet.WhatsNewSheet
import timber.log.Timber

/** The what's new sheet, shown over the activity on screen. Must be used on the main thread. */
internal interface WhatsNewPrompt {

    /**
     * Shows the sheet with [release] and suspends until the user closes it. It waits until an activity that may show
     * it is on screen, and shows it again on the next one when the activity is destroyed first, for example after a
     * rotation: only closing it ends the wait.
     *
     * Returns how it was closed. Returns [Answer.Failure] at once when the sheet cannot be shown, for example
     * because `WhatsNewInitializer` is not declared, and when attaching it to the activity fails. Cancelling the
     * caller removes the sheet.
     *
     * @param onShown Called on the main thread once per call, when the sheet is first on screen. It is not called
     * again when the sheet is shown again after a rotation, and never when the sheet could not be shown.
     */
    suspend fun show(
        release: WhatsNewRelease,
        onShown: () -> Unit,
    ): Answer<WhatsNewCloseMethod, Failure>
}

/** What [ActivityModalHost] returns for one showing of the sheet. */
internal sealed interface WhatsNewSheetAnswer {

    /** The user closed the sheet with [method]. */
    data class Closed(
        val method: WhatsNewCloseMethod,
    ) : WhatsNewSheetAnswer

    /** The activity was destroyed with the sheet open (a rotation included): it was not closed. */
    data object Destroyed : WhatsNewSheetAnswer
}

/**
 * @param modalHost Draws the sheet over the activity. Only tests pass it, to answer without drawing.
 */
internal class WhatsNewPromptImpl(
    private val activities: WhatsNewActivities,
    private val canShowOver: (ComponentActivity) -> Boolean,
    themeProvider: ThemeProvider,
    private val modalHost: ActivityModalHost = ActivityModalHost(themeProvider),
) : WhatsNewPrompt {

    override suspend fun show(
        release: WhatsNewRelease,
        onShown: () -> Unit,
    ): Answer<WhatsNewCloseMethod, Failure> {
        if (!activities.isTracking) {
            Timber.e("The what's new sheet cannot be shown: ${notTrackingFailure.message}")
            return Answer.Failure(notTrackingFailure)
        }
        // Held across the re-shows of showUntilClosed, so a rotation does not report the sheet again.
        var reported = false
        val reportShown = {
            if (!reported) {
                reported = true
                onShown()
            }
        }
        return showUntilClosed(release, reportShown)
    }

    // A destroyed activity did not close the sheet: it is shown again on the next resumed one.
    private tailrec suspend fun showUntilClosed(
        release: WhatsNewRelease,
        reportShown: () -> Unit,
    ): Answer<WhatsNewCloseMethod, Failure> = when (val answer = showUntilAnswered(release, reportShown)) {
        is Answer.Failure -> answer

        is Answer.Success -> when (val sheetAnswer = answer.value) {
            is WhatsNewSheetAnswer.Closed -> Answer.Success(sheetAnswer.method)
            WhatsNewSheetAnswer.Destroyed -> showUntilClosed(release, reportShown)
        }
    }

    private suspend fun showUntilAnswered(
        release: WhatsNewRelease,
        reportShown: () -> Unit,
    ): Answer<WhatsNewSheetAnswer, Failure> = coRunCatching {
        val activity = activities.awaitResumed(canShowOver)
        hidingFromAccessibility(activity.contentViews()) {
            modalHost.show<WhatsNewSheetAnswer>(activity, onDestroyAnswer = WhatsNewSheetAnswer.Destroyed) { answer ->
                // Runs once the sheet is in the composition, that is, attached on screen.
                LaunchedEffect(Unit) { reportShown() }
                WhatsNewSheet(
                    release = release,
                    onClose = { method -> answer(WhatsNewSheetAnswer.Closed(method)) },
                )
            }
        }
    }.thenFailure { error -> Failure.Unknown("What's new sheet could not be shown: ${error.message}", error) }

    private fun ComponentActivity.contentViews(): List<View> =
        findViewById<ViewGroup>(android.R.id.content).children.toList()

    // A screen reader must not reach the app behind the sheet while it is open.
    private suspend fun <T> hidingFromAccessibility(
        views: List<View>,
        block: suspend () -> T,
    ): T {
        val previous = views.map { view -> view.importantForAccessibility }
        views.forEach { view -> view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS }
        try {
            return block()
        } finally {
            views.forEachIndexed { index, view -> view.importantForAccessibility = previous[index] }
        }
    }

    private companion object {
        val notTrackingFailure: Failure = Failure.ResourceNotFound("WhatsNewInitializer is not declared")
    }
}
