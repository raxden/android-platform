package com.raxdenstudios.platform.consent.ui.consent.view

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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.raxdenstudios.commons.android.compose.model.StringResource
import com.raxdenstudios.commons.android.compose.preview.DevicePreviews
import com.raxdenstudios.platform.consent.R
import com.raxdenstudios.platform.consent.ui.consent.ConsentAction
import com.raxdenstudios.platform.consent.ui.consent.ConsentUIState
import com.raxdenstudios.platform.ui.composable.Button
import com.raxdenstudios.platform.ui.composable.Item
import com.raxdenstudios.platform.ui.composable.Label
import com.raxdenstudios.platform.ui.theme.PreviewTheme
import com.raxdenstudios.platform.ui.theme.Spacing

/**
 * The data consent question. "No, thanks" and "Accept" look the same, so no answer is favoured. The explanation
 * scrolls; the buttons stay in view.
 */
@Composable
internal fun ConsentContent(
    uiState: ConsentUIState,
    modifier: Modifier = Modifier,
    onAction: (ConsentAction) -> Unit = {},
    illustration: @Composable () -> Unit = { ConsentIllustration() },
) {
    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag(ConsentTestTags.SCREEN),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = Spacing.xLarge, vertical = Spacing.large),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xLarge, Alignment.CenterVertically),
            ) {
                Explanation(
                    illustration = illustration,
                    onPrivacyPolicyClick = { onAction(ConsentAction.OnPrivacyPolicyClicked) },
                )
                if (uiState.isChoosingSeparately) {
                    SeparateChoices(
                        isAnalyticsAllowed = uiState.isAnalyticsAllowed,
                        isCrashReportsAllowed = uiState.isCrashReportsAllowed,
                        onAnalyticsChange = { onAction(ConsentAction.OnAnalyticsChanged(it)) },
                        onCrashReportsChange = { onAction(ConsentAction.OnCrashReportsChanged(it)) },
                    )
                }
            }
            if (uiState.isChoosingSeparately) {
                SaveButton(onClick = { onAction(ConsentAction.OnSaveClicked) })
            } else {
                AnswerButtons(
                    canChooseSeparately = uiState.canChooseSeparately,
                    onRejectClick = { onAction(ConsentAction.OnRejectClicked) },
                    onAcceptClick = { onAction(ConsentAction.OnAcceptClicked) },
                    onChooseSeparatelyClick = { onAction(ConsentAction.OnChooseSeparatelyClicked) },
                )
            }
        }
    }
}

@Composable
private fun Explanation(
    illustration: @Composable () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xLarge),
    ) {
        illustration()
        Label.HeadlineMedium(
            modifier = Modifier.fillMaxWidth(),
            text = StringResource.ResourceId(R.string.consent_title),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
        )
        Label.BodyLarge(
            modifier = Modifier.fillMaxWidth(),
            text = StringResource.ResourceId(R.string.consent_message),
            textAlign = TextAlign.Center,
        )
        ExtraMessage()
        Label.BodyMedium(
            modifier = Modifier.fillMaxWidth(),
            text = StringResource.ResourceId(R.string.consent_change_later),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            modifier = Modifier.testTag(ConsentTestTags.PRIVACY_POLICY),
            onClick = onPrivacyPolicyClick,
        ) {
            Label.LabelLarge(text = StringResource.ResourceId(R.string.consent_privacy_policy))
        }
    }
}

// Empty in the library: an app fills it with a promise of its own, such as not using the data for ads.
@Composable
private fun ExtraMessage() {
    val text = StringResource.ResourceId(R.string.consent_extra_message)
    if (text.toText().isBlank()) return
    Label.BodyLarge(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(ConsentTestTags.EXTRA_MESSAGE),
        text = text,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun SeparateChoices(
    isAnalyticsAllowed: Boolean,
    isCrashReportsAllowed: Boolean,
    onAnalyticsChange: (Boolean) -> Unit,
    onCrashReportsChange: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Item.Card.Switch(
            modifier = Modifier.testTag(ConsentTestTags.ANALYTICS),
            title = StringResource.ResourceId(R.string.consent_analytics),
            description = StringResource.ResourceId(R.string.consent_analytics_description),
            checked = isAnalyticsAllowed,
            onCheckedChange = onAnalyticsChange,
        )
        Item.Card.Switch(
            modifier = Modifier.testTag(ConsentTestTags.CRASH_REPORTS),
            title = StringResource.ResourceId(R.string.consent_crash_reports),
            description = StringResource.ResourceId(R.string.consent_crash_reports_description),
            checked = isCrashReportsAllowed,
            onCheckedChange = onCrashReportsChange,
        )
    }
}

@Composable
private fun AnswerButtons(
    canChooseSeparately: Boolean,
    onRejectClick: () -> Unit,
    onAcceptClick: () -> Unit,
    onChooseSeparatelyClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EqualButtonsLayout(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.large),
            spacing = Spacing.medium,
        ) {
            Button.Default(
                modifier = Modifier.testTag(ConsentTestTags.REJECT),
                text = StringResource.ResourceId(R.string.consent_reject),
                onClick = onRejectClick,
            )
            Button.Default(
                modifier = Modifier.testTag(ConsentTestTags.ACCEPT),
                text = StringResource.ResourceId(R.string.consent_accept),
                onClick = onAcceptClick,
            )
        }
        if (canChooseSeparately) {
            TextButton(
                modifier = Modifier.testTag(ConsentTestTags.CHOOSE_SEPARATELY),
                onClick = onChooseSeparatelyClick,
            ) {
                Label.LabelLarge(text = StringResource.ResourceId(R.string.consent_choose_separately))
            }
        }
    }
}

@Composable
private fun SaveButton(
    onClick: () -> Unit,
) {
    Button.Default(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.large)
            .testTag(ConsentTestTags.SAVE),
        text = StringResource.ResourceId(R.string.consent_save),
        onClick = onClick,
    )
}

@DevicePreviews
@Composable
private fun ConsentContentPreview() {
    PreviewTheme {
        ConsentContent(uiState = ConsentUIState(canChooseSeparately = true))
    }
}

@DevicePreviews
@Composable
private fun ConsentContentSingleChoicePreview() {
    PreviewTheme {
        ConsentContent(uiState = ConsentUIState(canChooseSeparately = false))
    }
}

@DevicePreviews
@Composable
private fun ConsentContentSeparateChoicesPreview() {
    PreviewTheme {
        ConsentContent(
            uiState = ConsentUIState(
                canChooseSeparately = true,
                isChoosingSeparately = true,
                isAnalyticsAllowed = true,
                isCrashReportsAllowed = true,
            ),
        )
    }
}

internal object ConsentTestTags {
    const val SCREEN = "consent_screen"
    const val EXTRA_MESSAGE = "consent_extra_message"
    const val REJECT = "consent_reject"
    const val ACCEPT = "consent_accept"
    const val CHOOSE_SEPARATELY = "consent_choose_separately"
    const val ANALYTICS = "consent_analytics"
    const val CRASH_REPORTS = "consent_crash_reports"
    const val SAVE = "consent_save"
    const val PRIVACY_POLICY = "consent_privacy_policy"
}
