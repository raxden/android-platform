package com.raxdenstudios.platform.consent.ui.consent

import androidx.compose.runtime.Immutable
import com.raxdenstudios.platform.ui.Action
import com.raxdenstudios.platform.ui.UIEvent
import com.raxdenstudios.platform.ui.UIState

/** One-off effects of the data consent screen. */
internal sealed class ConsentUIEvent : UIEvent {

    /** Opens [url] in the browser, or shows [errorMessage] when no app can open it. */
    data class NavigateToUrl(
        val url: String,
        val errorMessage: String,
    ) : ConsentUIEvent()
}

/**
 * State of the data consent screen.
 *
 * @property canChooseSeparately "Choose separately" is offered next to the single yes or no.
 * @property isChoosingSeparately the two switches are shown instead of the single yes or no.
 * @property isAnalyticsAllowed switch of the usage statistics. Only used while choosing separately.
 * @property isCrashReportsAllowed switch of the crash reports. Only used while choosing separately.
 */
@Immutable
internal data class ConsentUIState(
    val canChooseSeparately: Boolean = false,
    val isChoosingSeparately: Boolean = false,
    val isAnalyticsAllowed: Boolean = false,
    val isCrashReportsAllowed: Boolean = false,
) : UIState()

/** User inputs of the data consent screen, handled by [ConsentViewModel]. */
internal sealed class ConsentAction : Action {

    /** "Accept": allows usage statistics and crash reports. */
    data object OnAcceptClicked : ConsentAction()

    /** "No, thanks": allows neither. */
    data object OnRejectClicked : ConsentAction()

    /** "Choose separately": shows one switch for each. */
    data object OnChooseSeparatelyClicked : ConsentAction()

    data class OnAnalyticsChanged(
        val isAllowed: Boolean,
    ) : ConsentAction()

    data class OnCrashReportsChanged(
        val isAllowed: Boolean,
    ) : ConsentAction()

    /** "Save my choice": allows what the switches say. */
    data object OnSaveClicked : ConsentAction()

    data object OnPrivacyPolicyClicked : ConsentAction()
}
