package com.raxdenstudios.platform.device.domain.usecase

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.commons.permissions.model.Permission
import com.raxdenstudios.commons.permissions.model.PermissionResult
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.data.repository.PermissionRepository
import com.raxdenstudios.platform.device.domain.model.PermissionRationale
import com.raxdenstudios.platform.device.inapp.isNoResumedActivity
import com.raxdenstudios.platform.device.inapp.noResumedActivityFailure
import com.raxdenstudios.platform.device.permission.PermissionRationalePrompt
import com.raxdenstudios.platform.device.permission.PermissionRequestQueue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Requests a permission and, when the system asks for an explanation first (the user already denied it
 * once), shows a modal with the app's own texts before asking again.
 *
 * It can be called from any ViewModel and any dispatcher: the modal is shown over the resumed activity
 * with the app theme, and the screen adds nothing to its UI. It always resumes: closing the modal, or
 * destroying the activity while it is open (rotation included), counts as [Result.Denied].
 *
 * Simultaneous calls are queued: a call made while another one is still being answered waits for it, and
 * then checks the permission again, so it asks nothing if the first one got it granted. Cancelling a
 * call lets the next one go on.
 *
 * ## Setup
 *
 * Enable [com.raxdenstudios.platform.device.initializer.PermissionsInitializer], or attach every
 * activity to the `PermissionsManager` from Koin yourself.
 *
 * ## Usage
 *
 * ```kotlin
 * safeLaunch {
 *     requestPermissionWithRationaleUseCase(
 *         RequestPermissionWithRationaleUseCase.Params(
 *             permission = Permission.RecordAudio,
 *             rationale = PermissionRationale(
 *                 title = StringResource.ResourceId(R.string.microphone_rationale_title),
 *                 message = StringResource.ResourceId(R.string.microphone_rationale_message),
 *                 confirmLabel = StringResource.ResourceId(R.string.microphone_rationale_confirm),
 *                 dismissLabel = StringResource.ResourceId(R.string.microphone_rationale_dismiss),
 *             ),
 *         ),
 *     ).onSuccess { result ->
 *         if (result is RequestPermissionWithRationaleUseCase.Result.Granted) startRecording()
 *     }
 * }
 * ```
 *
 * [Answer.Failure] means the user could not be asked. [isNoResumedActivity] recognises the case where no
 * activity is attached, or the modal was needed and none was in the foreground. An activity is not in the
 * foreground yet while it is being created, so request from a user action or once the screen is resumed.
 */
interface RequestPermissionWithRationaleUseCase :
    SuspendUseCase<RequestPermissionWithRationaleUseCase.Params, RequestPermissionWithRationaleUseCase.Result> {

    /**
     * @property permission the permission to request.
     * @property rationale texts of the modal, shown only when the system asks for an explanation.
     */
    data class Params(
        val permission: Permission,
        val rationale: PermissionRationale,
    )

    /** How the request ended. The modal is already handled, so there is no "rationale" outcome. */
    sealed interface Result {

        /** The permission is granted, now or from before. */
        data object Granted : Result

        /**
         * The permission is not granted: the user denied it, closed the modal, or the system does not
         * show its dialog any more.
         */
        data object Denied : Result
    }
}

internal class RequestPermissionWithRationaleUseCaseImpl(
    private val permissionRepository: PermissionRepository,
    private val rationalePrompt: PermissionRationalePrompt,
    private val requestQueue: PermissionRequestQueue,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : RequestPermissionWithRationaleUseCase {

    override suspend fun invoke(
        params: RequestPermissionWithRationaleUseCase.Params,
    ): Answer<RequestPermissionWithRationaleUseCase.Result, Failure> = withContext(mainDispatcher) {
        requestQueue.enqueue { checkAndRequest(params) }
    }

    private suspend fun checkAndRequest(
        params: RequestPermissionWithRationaleUseCase.Params,
    ): Answer<RequestPermissionWithRationaleUseCase.Result, Failure> =
        permissionRepository.hasPermission(params.permission).coFlatMap { hasPermission ->
            when {
                hasPermission -> Answer.Success(RequestPermissionWithRationaleUseCase.Result.Granted)

                // Without this check the manager would report a denial the user never gave.
                !rationalePrompt.hasActivity() -> Answer.Failure(noResumedActivityFailure)

                else -> request(params)
            }
        }

    private suspend fun request(
        params: RequestPermissionWithRationaleUseCase.Params,
    ): Answer<RequestPermissionWithRationaleUseCase.Result, Failure> =
        permissionRepository.requestPermission(params.permission).coFlatMap { result ->
            when (result) {
                is PermissionResult.Rationale -> explainAndRequest(params)
                else -> Answer.Success(result.toResult())
            }
        }

    private suspend fun explainAndRequest(
        params: RequestPermissionWithRationaleUseCase.Params,
    ): Answer<RequestPermissionWithRationaleUseCase.Result, Failure> =
        rationalePrompt.show(params.rationale).coFlatMap { isConfirmed ->
            if (isConfirmed) {
                permissionRepository.requestPermissionAfterRationale(params.permission)
                    .then { result -> result.toResult() }
            } else {
                Answer.Success(RequestPermissionWithRationaleUseCase.Result.Denied)
            }
        }

    private fun PermissionResult.toResult(): RequestPermissionWithRationaleUseCase.Result = when (this) {
        is PermissionResult.Granted -> RequestPermissionWithRationaleUseCase.Result.Granted

        // Rationale never gets here from a request made after the modal; it would not be a grant anyway.
        is PermissionResult.Denied,
        is PermissionResult.Rationale,
        -> RequestPermissionWithRationaleUseCase.Result.Denied
    }
}
