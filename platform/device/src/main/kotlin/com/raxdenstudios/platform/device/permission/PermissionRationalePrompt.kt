package com.raxdenstudios.platform.device.permission

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.domain.model.PermissionRationale
import com.raxdenstudios.platform.device.inapp.isNoResumedActivity
import com.raxdenstudios.platform.device.inapp.noResumedActivityFailure
import com.raxdenstudios.platform.device.modal.ActivityModalHost
import com.raxdenstudios.platform.ui.composable.Dialog
import com.raxdenstudios.platform.ui.theme.ThemeProvider

/**
 * Modal that explains why the app needs a permission, shown over the resumed activity among the ones
 * attached to the `PermissionsManager`. Must be used on the main thread.
 */
internal interface PermissionRationalePrompt {

    /**
     * Whether any activity is attached and alive. When there is none the `PermissionsManager` cannot
     * show the system dialog either and reports a denial the user never gave.
     */
    fun hasActivity(): Boolean

    /**
     * Shows [rationale] and suspends until it is answered.
     *
     * [Answer.Success] is `true` when the user confirms, and `false` when they tap the dismiss button,
     * press back, tap outside or the activity is destroyed (rotation included). [Answer.Failure] means
     * the modal could not be shown; [isNoResumedActivity] recognises that no activity was resumed.
     */
    suspend fun show(
        rationale: PermissionRationale,
    ): Answer<Boolean, Failure>
}

internal class PermissionRationalePromptImpl(
    private val attachedActivities: AttachedActivities,
    themeProvider: ThemeProvider,
) : PermissionRationalePrompt {

    private val modalHost = ActivityModalHost(themeProvider)

    override fun hasActivity(): Boolean = attachedActivities.hasAlive()

    override suspend fun show(
        rationale: PermissionRationale,
    ): Answer<Boolean, Failure> {
        val activity = attachedActivities.resumed() ?: return Answer.Failure(noResumedActivityFailure)
        return coRunCatching {
            modalHost.show(activity, onDestroyAnswer = false) { answer ->
                Dialog.Simple(
                    title = rationale.title,
                    message = rationale.message,
                    confirmButton = rationale.confirmLabel to { answer(true) },
                    dismissButton = rationale.dismissLabel to { answer(false) },
                    onDismissRequest = { answer(false) },
                )
            }
        }.thenFailure { Failure.Unknown("Permission rationale could not be shown: ${it.message}", it) }
    }
}
