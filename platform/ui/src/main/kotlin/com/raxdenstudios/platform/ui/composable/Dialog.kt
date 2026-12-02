package com.raxdenstudios.platform.ui.composable

import android.annotation.SuppressLint
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.raxdenstudios.commons.android.compose.model.StringResource
import com.raxdenstudios.commons.android.compose.model.StringResource.PlainText
import com.raxdenstudios.commons.android.compose.preview.DevicePreviews
import com.raxdenstudios.platform.ui.theme.AppComposeTheme

object Dialog {

    /**
     * Alert dialog with a title, a message, a confirm button and an optional dismiss button. Built on
     * [EdgeToEdgeAlertDialog], so the system bar icons keep the appearance of the screen below while it is open.
     *
     * @param title the dialog title.
     * @param message the dialog body.
     * @param confirmButton label and click callback of the main button.
     * @param onDismissRequest called on back and on a tap outside the card.
     * @param isVisible whether the dialog is shown; `false` emits nothing.
     * @param dismissButton label and click callback of the secondary button, if any.
     */
    // A modifier parameter would break callers that pass the optional parameters by position.
    @Suppress("ModifierMissing")
    @Composable
    fun Simple(
        title: StringResource,
        message: StringResource,
        confirmButton: Pair<StringResource, () -> Unit>,
        onDismissRequest: () -> Unit,
        isVisible: Boolean = true,
        dismissButton: Pair<StringResource, () -> Unit>? = null,
    ) {
        if (!isVisible) return

        EdgeToEdgeAlertDialog(
            title = { Label.HeadlineSmall(title) },
            text = { Label.BodyMedium(message) },
            onDismissRequest = onDismissRequest,
            dismissButton = dismissButton?.let { (label, onClick) ->
                {
                    TextButton(
                        content = { Label.BodyMedium(label) },
                        onClick = onClick,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    content = { Label.BodyMedium(confirmButton.first) },
                    onClick = confirmButton.second,
                )
            },
        )
    }
}

@SuppressLint("VisibleForTests")
@DevicePreviews
@Composable
private fun ErrorDialogPreview() {
    AppComposeTheme {
        Dialog.Simple(
            title = PlainText("Lorem Ipsum"),
            message = PlainText(
                "Lorem ipsum dolor sit amet, consectetur adipiscing elit, sed do eiusmod " +
                    "tempor incididunt ut labore et dolore magna aliqua.",
            ),
            confirmButton = PlainText("ok") to {},
            onDismissRequest = {},
        )
    }
}
