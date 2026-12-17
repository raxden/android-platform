package com.raxdenstudios.platform.consent.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.raxdenstudios.commons.android.compose.model.StringResource
import com.raxdenstudios.commons.android.compose.preview.DevicePreviews
import com.raxdenstudios.platform.consent.R
import com.raxdenstudios.platform.ui.Component
import com.raxdenstudios.platform.ui.ScreenState
import com.raxdenstudios.platform.ui.UIEvent
import com.raxdenstudios.platform.ui.composable.Header
import com.raxdenstudios.platform.ui.composable.Item
import com.raxdenstudios.platform.ui.theme.PreviewTheme
import com.raxdenstudios.platform.ui.theme.Spacing
import org.koin.compose.viewmodel.koinViewModel

/**
 * Privacy section of a Settings screen: a header and one switch for usage statistics and one for crash reports. Each
 * change is applied and saved at once. Nothing is drawn while the consent is not known.
 *
 * The question tells the user that they can change their mind in Settings, so every app that uses
 * [com.raxdenstudios.platform.consent.domain.RequestConsentUseCase] must show this section, or its own rows made with
 * [com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCase] and
 * [com.raxdenstudios.platform.consent.domain.SaveConsentUseCase].
 *
 * ```kotlin
 * ConsentSettingsSection(screenState = screenState)
 * ```
 */
@Composable
fun ConsentSettingsSection(
    screenState: ScreenState,
    modifier: Modifier = Modifier,
) {
    ConsentSettingsComponent(
        modifier = modifier,
        screenState = screenState,
        viewModel = koinViewModel(),
    ).invoke()
}

private class ConsentSettingsComponent(
    modifier: Modifier,
    screenState: ScreenState,
    viewModel: ConsentSettingsViewModel,
) : Component<ConsentSettingsUIState, UIEvent>(
    modifier = modifier,
    screenState = screenState,
    viewModel = viewModel,
) {

    @Composable
    override fun Content(
        uiState: ConsentSettingsUIState,
    ) {
        ConsentSettingsContent(
            uiState = uiState,
            onAction = onAction,
        )
    }

    override suspend fun handleUIEvent(
        uiEvent: UIEvent,
    ) = Unit
}

@Composable
internal fun ConsentSettingsContent(
    uiState: ConsentSettingsUIState,
    modifier: Modifier = Modifier,
    onAction: (ConsentSettingsAction) -> Unit = {},
) {
    when (val switches = uiState.switches) {
        ConsentSwitches.Unknown -> Unit

        is ConsentSwitches.Known -> Switches(
            modifier = modifier,
            switches = switches,
            onAnalyticsChange = { onAction(ConsentSettingsAction.OnAnalyticsChanged(it)) },
            onCrashReportsChange = { onAction(ConsentSettingsAction.OnCrashReportsChanged(it)) },
        )
    }
}

@Composable
private fun Switches(
    switches: ConsentSwitches.Known,
    onAnalyticsChange: (Boolean) -> Unit,
    onCrashReportsChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.testTag(ConsentSettingsTestTags.SECTION),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        Header.Section(title = StringResource.ResourceId(R.string.consent_settings_title))
        Item.Card.Switch(
            modifier = Modifier.testTag(ConsentSettingsTestTags.ANALYTICS),
            title = StringResource.ResourceId(R.string.consent_analytics),
            description = StringResource.ResourceId(R.string.consent_analytics_description),
            checked = switches.isAnalyticsAllowed,
            onCheckedChange = onAnalyticsChange,
        )
        Item.Card.Switch(
            modifier = Modifier.testTag(ConsentSettingsTestTags.CRASH_REPORTS),
            title = StringResource.ResourceId(R.string.consent_crash_reports),
            description = StringResource.ResourceId(R.string.consent_crash_reports_description),
            checked = switches.isCrashReportsAllowed,
            onCheckedChange = onCrashReportsChange,
        )
    }
}

@DevicePreviews
@Composable
private fun ConsentSettingsContentPreview() {
    PreviewTheme {
        ConsentSettingsContent(
            uiState = ConsentSettingsUIState(
                switches = ConsentSwitches.Known(isAnalyticsAllowed = true, isCrashReportsAllowed = false),
            ),
        )
    }
}

internal object ConsentSettingsTestTags {
    const val SECTION = "consent_settings_section"
    const val ANALYTICS = "consent_settings_analytics"
    const val CRASH_REPORTS = "consent_settings_crash_reports"
}
