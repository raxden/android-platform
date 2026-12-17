package com.raxdenstudios.platform.device.appupdate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.raxdenstudios.commons.android.compose.model.StringResource
import com.raxdenstudios.commons.android.compose.preview.DevicePreviews
import com.raxdenstudios.platform.device.R
import com.raxdenstudios.platform.ui.composable.Button
import com.raxdenstudios.platform.ui.composable.Label
import com.raxdenstudios.platform.ui.theme.PreviewTheme
import com.raxdenstudios.platform.ui.theme.Spacing
import androidx.compose.ui.window.Dialog as WindowDialog

/**
 * Full screen over the whole app while the installed version is no longer supported. It has its own window, so it also
 * covers the sheets and dialogs of the app that are already open. The only way on is [onUpdateClick]: [onBack] must not
 * open the app behind it.
 */
@Composable
internal fun RequiredUpdateScreen(
    appName: String,
    illustration: @Composable () -> Unit,
    onUpdateClick: () -> Unit,
    onBack: () -> Unit,
) {
    WindowDialog(
        onDismissRequest = onBack,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        MatchSystemBarsToBackground()
        RequiredUpdateContent(
            appName = appName,
            illustration = illustration,
            onUpdateClick = onUpdateClick,
        )
    }
}

// The dialog has its own window, which does not inherit the edge-to-edge bar style of the activity.
@Composable
private fun MatchSystemBarsToBackground() {
    val view = LocalView.current
    val useDarkIcons = MaterialTheme.colorScheme.background.luminance() > LIGHT_BACKGROUND_LUMINANCE
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = useDarkIcons
            isAppearanceLightNavigationBars = useDarkIcons
        }
    }
}

@Composable
private fun RequiredUpdateContent(
    appName: String,
    illustration: @Composable () -> Unit,
    onUpdateClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag(RequiredUpdateTestTags.SCREEN),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = Spacing.xLarge, vertical = Spacing.large),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Explanation(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                appName = appName,
                illustration = illustration,
            )
            Button.Default(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(RequiredUpdateTestTags.UPDATE),
                text = StringResource.ResourceId(R.string.in_app_update_required_action),
                onClick = onUpdateClick,
            )
        }
    }
}

@Composable
private fun Explanation(
    appName: String,
    illustration: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xLarge, Alignment.CenterVertically),
    ) {
        illustration()
        Label.HeadlineMedium(
            modifier = Modifier.fillMaxWidth(),
            text = StringResource.ResourceId(R.string.in_app_update_required_title),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
        )
        Label.BodyLarge(
            modifier = Modifier.fillMaxWidth(),
            text = StringResource.ResourceId(R.string.in_app_update_required_message, listOf(appName)),
            textAlign = TextAlign.Center,
        )
    }
}

internal object RequiredUpdateTestTags {
    const val SCREEN = "app_update_required_screen"
    const val UPDATE = "app_update_required_update"
}

private const val LIGHT_BACKGROUND_LUMINANCE = 0.5f

@DevicePreviews
@Composable
private fun RequiredUpdateContentPreview() {
    PreviewTheme {
        RequiredUpdateContent(
            appName = "RadioSquare",
            illustration = { AppUpdateIllustration() },
            onUpdateClick = {},
        )
    }
}
