package com.raxdenstudios.platform.consent.ui.settings

import androidx.compose.runtime.Immutable
import com.raxdenstudios.platform.ui.Action
import com.raxdenstudios.platform.ui.UIState

/** State of the privacy switches of Settings. */
@Immutable
internal data class ConsentSettingsUIState(
    val switches: ConsentSwitches = ConsentSwitches.Unknown,
) : UIState()

/** The switches, or nothing while the consent is not known. */
internal sealed interface ConsentSwitches {

    data object Unknown : ConsentSwitches

    data class Known(
        val isAnalyticsAllowed: Boolean,
        val isCrashReportsAllowed: Boolean,
    ) : ConsentSwitches
}

/** User inputs of the privacy switches, handled by [ConsentSettingsViewModel]. */
internal sealed class ConsentSettingsAction : Action {

    data class OnAnalyticsChanged(
        val isAllowed: Boolean,
    ) : ConsentSettingsAction()

    data class OnCrashReportsChanged(
        val isAllowed: Boolean,
    ) : ConsentSettingsAction()
}
