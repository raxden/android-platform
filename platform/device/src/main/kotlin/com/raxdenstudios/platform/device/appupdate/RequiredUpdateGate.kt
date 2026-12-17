package com.raxdenstudios.platform.device.appupdate

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.commons.core.ext.onFailure
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.domain.model.AppUpdateRequirement
import com.raxdenstudios.platform.device.domain.usecase.GetAppUpdateRequirementUseCase
import com.raxdenstudios.platform.device.inapp.InAppUpdate
import com.raxdenstudios.platform.device.inapp.InAppUpdateLaunchResult
import com.raxdenstudios.platform.device.inapp.InAppUpdateState
import com.raxdenstudios.platform.device.inapp.InAppUpdateTracker
import com.raxdenstudios.platform.device.inapp.InAppUpdateType
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import timber.log.Timber

/** Keeps the app blocked while its installed version is no longer supported. Must be used on the main thread. */
internal interface RequiredUpdateGate {

    /**
     * Shows the required update screen and starts the immediate flow of Play once. After that only a tap on the button
     * starts it again, so closing the window of Play leaves the user on the screen. On a tap, the store listing is
     * opened when Play cannot run the update.
     *
     * The policy is read again each time the app comes back to the foreground. It returns the new requirement when it
     * is not a required update any more; a policy that cannot be read keeps the app blocked. It fails only when the
     * screen cannot be shown.
     */
    suspend fun block(
        requirement: AppUpdateRequirement.Required,
    ): Answer<AppUpdateRequirement, Failure>
}

internal class RequiredUpdateGateImpl(
    private val getAppUpdateRequirementUseCase: GetAppUpdateRequirementUseCase,
    private val inAppUpdate: InAppUpdate,
    private val activities: AppUpdateActivities,
    private val prompt: RequiredUpdatePrompt,
    private val tracker: InAppUpdateTracker,
) : RequiredUpdateGate {

    override suspend fun block(
        requirement: AppUpdateRequirement.Required,
    ): Answer<AppUpdateRequirement, Failure> = coroutineScope {
        tracker.requiredShown(requirement.installedVersionCode, requirement.minVersionCode)
        launch { startOnceOnScreen() }
        // The first one to arrive ends the other: a lifted requirement takes the screen away.
        val answer = merge(
            flow { emit(prompt.show(onUpdateClick = { launch { onUpdateClicked() } })) },
            flow { emit(Answer.Success(awaitNotRequired())) },
        ).first()
        coroutineContext.cancelChildren()
        answer
    }

    private suspend fun startOnceOnScreen() {
        activities.awaitResumed()
        isTakenOverByPlay()
    }

    private suspend fun onUpdateClicked() {
        tracker.requiredClicked()
        if (isTakenOverByPlay()) return
        inAppUpdate.openStoreListing()
            .onFailure { failure -> Timber.w("Store listing could not be opened: ${failure.message}") }
    }

    private suspend fun isTakenOverByPlay(): Boolean = if (isDownloaded()) {
        install()
    } else {
        when (inAppUpdate.launch(InAppUpdateType.IMMEDIATE).getValueOrNull()) {
            InAppUpdateLaunchResult.Started -> true

            // Either another launch is still waiting for Play, or Play has just said that the download is ready.
            InAppUpdateLaunchResult.AlreadyInProgress -> !isDownloaded() || install()

            InAppUpdateLaunchResult.NotAvailable,
            InAppUpdateLaunchResult.NotAllowed,
            null,
            -> false
        }
    }

    private fun isDownloaded(): Boolean = inAppUpdate.state.value == InAppUpdateState.Downloaded

    private suspend fun install(): Boolean = inAppUpdate.completeUpdate() is Answer.Success

    // The requirement has just been read for the activity already on screen, if there is one.
    private suspend fun awaitNotRequired(): AppUpdateRequirement = activities.observeResumed()
        .drop(if (activities.hasResumed()) 1 else 0)
        .mapNotNull { getAppUpdateRequirementUseCase(GetAppUpdateRequirementUseCase.Params).getValueOrNull() }
        .first { requirement -> requirement !is AppUpdateRequirement.Required }
}
