package com.raxdenstudios.platform.device.domain.model

import com.raxdenstudios.commons.android.compose.model.StringResource

/**
 * Texts of the modal that explains why the app needs a permission. The library ships none: every app
 * gives its own.
 *
 * @property title title of the modal.
 * @property message why the app needs the permission.
 * @property confirmLabel button that asks the system for the permission again.
 * @property dismissLabel button that closes the modal without asking.
 */
data class PermissionRationale(
    val title: StringResource,
    val message: StringResource,
    val confirmLabel: StringResource,
    val dismissLabel: StringResource,
)
