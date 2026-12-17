package com.raxdenstudios.platform.device.appupdate

import androidx.activity.ComponentActivity
import androidx.annotation.MainThread
import com.raxdenstudios.commons.android.compose.model.StringResource
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.commons.core.ext.onFailure
import com.raxdenstudios.commons.coroutines.CoroutineScopeProvider
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.device.R
import com.raxdenstudios.platform.device.inapp.InAppUpdate
import com.raxdenstudios.platform.device.inapp.InAppUpdateState
import com.raxdenstudios.platform.device.inapp.InAppUpdateTracker
import com.raxdenstudios.platform.ui.composable.Dialog
import com.raxdenstudios.platform.ui.modal.ActivityModalHost
import com.raxdenstudios.platform.ui.theme.ThemeProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Offers to restart the app when an optional update has finished downloading, over whatever activity is on screen at
 * that moment. The download can take minutes, so it does not depend on the caller that asked for the update.
 */
@MainThread
internal interface DownloadedUpdatePrompt {

    /**
     * Starts waiting for the download; nothing happens if it was already waiting. "Later" is respected until the
     * process ends or [stop] is called.
     */
    fun start()

    /** Stops waiting and closes the dialog if it is open. */
    fun stop()
}

/** It must be a singleton: [job] keeps two dialogs from being shown. */
internal class DownloadedUpdatePromptImpl(
    private val inAppUpdate: InAppUpdate,
    private val activities: AppUpdateActivities,
    private val tracker: InAppUpdateTracker,
    private val scopeProvider: CoroutineScopeProvider,
    themeProvider: ThemeProvider,
) : DownloadedUpdatePrompt {

    private val modalHost = ActivityModalHost(themeProvider)
    private var job: Job? = null

    override fun start() {
        if (job?.isActive == true) return
        job = scopeProvider.main.launch { awaitDownloads() }
    }

    override fun stop() {
        job?.cancel()
        job = null
    }

    private suspend fun awaitDownloads() {
        inAppUpdate.state
            .map { state -> state == InAppUpdateState.Downloaded }
            .distinctUntilChanged()
            .collectLatest { isDownloaded -> if (isDownloaded) offerRestart() }
    }

    // Asked again after a rotation, and when the install fails: the update is still downloaded. A dialog that cannot be
    // shown is not tried again, and it must not crash the app: nobody is waiting for the result.
    private suspend fun offerRestart() {
        var isPending = true
        while (isPending) {
            isPending = when (ask(activities.awaitResumed())) {
                Choice.RESTART -> !isInstalled()
                Choice.LATER -> false.also { tracker.restartDismissed() }
                Choice.NONE -> true
                null -> false
            }
        }
    }

    private suspend fun isInstalled(): Boolean {
        tracker.restartClicked()
        val answer = inAppUpdate.completeUpdate()
            .onFailure { failure -> Timber.w("Downloaded update could not be installed: ${failure.message}") }
        return answer is Answer.Success
    }

    private suspend fun ask(
        activity: ComponentActivity,
    ): Choice? = coRunCatching { showDialog(activity) }
        .onFailure { error -> Timber.w(error, "Downloaded update dialog could not be shown") }
        .getValueOrNull()

    private suspend fun showDialog(
        activity: ComponentActivity,
    ): Choice = modalHost.show(activity, onDestroyAnswer = Choice.NONE) { answer ->
        Dialog.Simple(
            title = StringResource.ResourceId(R.string.in_app_update_ready_title),
            message = StringResource.ResourceId(R.string.in_app_update_ready_message, listOf(activity.appName())),
            confirmButton = StringResource.ResourceId(R.string.in_app_update_ready_restart) to {
                answer(Choice.RESTART)
            },
            dismissButton = StringResource.ResourceId(R.string.in_app_update_ready_later) to { answer(Choice.LATER) },
            onDismissRequest = { answer(Choice.LATER) },
        )
    }

    private enum class Choice {
        RESTART,
        LATER,

        /** The activity was destroyed before the user answered. */
        NONE,
    }
}
