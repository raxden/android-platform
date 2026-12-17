package com.raxdenstudios.platform.device.domain.usecase

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.onFailure
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.appupdate.AppUpdateActivities
import com.raxdenstudios.platform.device.appupdate.DownloadedUpdatePrompt
import com.raxdenstudios.platform.device.appupdate.RequiredUpdateGate
import com.raxdenstudios.platform.device.domain.model.AppUpdateRequirement
import com.raxdenstudios.platform.device.inapp.InAppUpdate
import com.raxdenstudios.platform.device.inapp.InAppUpdateType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Checks the remote update policy ([GetAppUpdateRequirementUseCase]) and runs the whole update: the flows of Google
 * Play and the screens around them. The screens are shown over the activity on screen with the theme of the app, and
 * the app adds nothing to its UI.
 *
 * - **Required**: a full screen blocks the app and the immediate flow of Play starts once. The only way on is its
 *   "Update" button, which starts the flow again, or opens the store when Play cannot run it. Going back sends the app
 *   to the background, and after a rotation the screen is shown again. The policy is checked again each time the app
 *   comes back, and the call returns when the update is not required any more.
 * - **Optional**: Play offers the download once per process, also when it could not start, and the call returns. When
 *   the download finishes, a dialog offers to restart the app, on whatever screen the user is.
 * - **None**: it returns at once and shows nothing.
 *
 * So the app can be used when it returns. It can be called from any dispatcher, also before an activity is on screen:
 * a required or optional update waits for one. Simultaneous calls are queued and check the policy in turn, so calling
 * it on every resume never shows two screens.
 *
 * ## Setup
 *
 * Publish the policy in Remote Config (see [GetAppUpdateRequirementUseCase]) and attach the main activity to
 * [InAppUpdate] in its `onCreate`. If no activity is ever attached, a required or optional update never returns,
 * because it cannot tell that from an activity that has not opened yet.
 *
 * ## Usage
 *
 * Call it each time the main screen resumes, from a ViewModel that lives as long as its activity: cancelling the call
 * takes the required update screen away.
 *
 * ```kotlin
 * private fun onResumed() = safeLaunch {
 *     requestAppUpdateUseCase(RequestAppUpdateUseCase.Params)
 *         .onFailure { failure -> Timber.w("Unable to request the app update: ${failure.message}") }
 * }
 * ```
 *
 * [Answer.Failure] means that the policy could not be read or the required update screen could not be shown. The app
 * can go on: an outage never blocks it. An optional update that Play cannot start is only logged.
 */
interface RequestAppUpdateUseCase : SuspendUseCase<RequestAppUpdateUseCase.Params, Unit> {

    /** Input marker: the call takes no parameters, the policy is always read again. */
    data object Params
}

/** It must be a singleton: it queues the calls and remembers that the optional update was offered. */
internal class RequestAppUpdateUseCaseImpl(
    private val getAppUpdateRequirementUseCase: GetAppUpdateRequirementUseCase,
    private val requiredUpdateGate: RequiredUpdateGate,
    private val downloadedUpdatePrompt: DownloadedUpdatePrompt,
    private val inAppUpdate: InAppUpdate,
    private val activities: AppUpdateActivities,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : RequestAppUpdateUseCase {

    private val mutex = Mutex()
    private var isOptionalUpdateOffered = false

    override suspend fun invoke(
        params: RequestAppUpdateUseCase.Params,
    ): Answer<Unit, Failure> = withContext(mainDispatcher) {
        mutex.withLock {
            getAppUpdateRequirementUseCase(GetAppUpdateRequirementUseCase.Params)
                .coFlatMap { requirement -> resolve(requirement) }
        }
    }

    private suspend fun resolve(
        requirement: AppUpdateRequirement,
    ): Answer<Unit, Failure> = when (requirement) {
        is AppUpdateRequirement.Required -> blockUntilNotRequired(requirement)

        is AppUpdateRequirement.Optional -> {
            downloadedUpdatePrompt.start()
            offerOptionalUpdateOnce()
            Answer.Success(Unit)
        }

        AppUpdateRequirement.None -> {
            // An update downloaded before the policy changed, or before the process restarted, is still pending.
            downloadedUpdatePrompt.start()
            Answer.Success(Unit)
        }
    }

    // The required screen installs a downloaded update by itself, so the two are never on screen together.
    private suspend fun blockUntilNotRequired(
        requirement: AppUpdateRequirement.Required,
    ): Answer<Unit, Failure> {
        downloadedUpdatePrompt.stop()
        return requiredUpdateGate.block(requirement).coFlatMap { newRequirement -> resolve(newRequirement) }
    }

    private suspend fun offerOptionalUpdateOnce() {
        if (isOptionalUpdateOffered) return
        activities.awaitResumed()
        isOptionalUpdateOffered = true
        inAppUpdate.launch(InAppUpdateType.FLEXIBLE)
            .onFailure { failure -> Timber.w("Optional update could not be started: ${failure.message}") }
    }
}
