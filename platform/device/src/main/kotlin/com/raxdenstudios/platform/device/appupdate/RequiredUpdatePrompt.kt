package com.raxdenstudios.platform.device.appupdate

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.ui.modal.ActivityModalHost
import com.raxdenstudios.platform.ui.theme.ThemeProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest

/** The required update screen, shown over the activity on screen. Must be used on the main thread. */
internal interface RequiredUpdatePrompt {

    /**
     * Shows the screen and keeps it until the caller is cancelled: [onUpdateClick] does not close it. It waits for an
     * activity when there is none, and follows the one on screen: it moves when the activity is created again (for
     * example after a rotation) and when another attached activity opens. Going back sends the app to the background.
     *
     * It only returns when the screen cannot be shown.
     */
    suspend fun show(
        onUpdateClick: () -> Unit,
    ): Answer.Failure<Failure>
}

internal class RequiredUpdatePromptImpl(
    private val activities: AppUpdateActivities,
    private val illustration: @Composable () -> Unit,
    themeProvider: ThemeProvider,
) : RequiredUpdatePrompt {

    private val modalHost = ActivityModalHost(themeProvider)

    // The same activity comes back when the window of Play closes: its screen is still there and is not shown again.
    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun show(
        onUpdateClick: () -> Unit,
    ): Answer.Failure<Failure> = activities.observeResumed()
        .distinctUntilChanged { old, new -> old === new }
        .mapLatest { activity -> showUntilDestroyed(activity, onUpdateClick) }
        .filterIsInstance<Answer.Failure<Failure>>()
        .first()

    private suspend fun showUntilDestroyed(
        activity: ComponentActivity,
        onUpdateClick: () -> Unit,
    ): Answer<Unit, Failure> = coRunCatching {
        modalHost.show(activity, onDestroyAnswer = Unit) {
            RequiredUpdateScreen(
                appName = activity.appName(),
                illustration = illustration,
                onUpdateClick = onUpdateClick,
                onBack = { activity.moveTaskToBack(true) },
            )
        }
    }.thenFailure { error -> Failure.Unknown("Required update screen could not be shown: ${error.message}", error) }
}

/** Name of the app as the launcher shows it. */
internal fun ComponentActivity.appName(): String = applicationInfo.loadLabel(packageManager).toString()
