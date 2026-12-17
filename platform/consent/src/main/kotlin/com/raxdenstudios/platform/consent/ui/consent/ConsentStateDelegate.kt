package com.raxdenstudios.platform.consent.ui.consent

import com.raxdenstudios.platform.ui.StateDelegate
import com.raxdenstudios.platform.ui.StateDelegateImpl

/** State transitions of the data consent screen. */
internal interface ConsentStateDelegate : StateDelegate<ConsentUIState> {

    /** Sets whether the switches are offered, and how they start. */
    fun updateOptions(
        canChooseSeparately: Boolean,
        isAnalyticsAllowed: Boolean,
        isCrashReportsAllowed: Boolean,
    )

    /** Replaces the single yes or no with one switch for each kind of data. */
    fun showSeparateChoices()

    /** Moves the switch of the usage statistics. Nothing is saved yet. */
    fun updateAnalyticsAllowed(
        isAllowed: Boolean,
    )

    /** Moves the switch of the crash reports. Nothing is saved yet. */
    fun updateCrashReportsAllowed(
        isAllowed: Boolean,
    )
}

internal class ConsentStateDelegateImpl :
    StateDelegateImpl<ConsentUIState>(),
    ConsentStateDelegate {

    override val initialUIState: ConsentUIState
        get() = ConsentUIState()

    override fun updateOptions(
        canChooseSeparately: Boolean,
        isAnalyticsAllowed: Boolean,
        isCrashReportsAllowed: Boolean,
    ) {
        updateState { value ->
            value.copy(
                canChooseSeparately = canChooseSeparately,
                isAnalyticsAllowed = isAnalyticsAllowed,
                isCrashReportsAllowed = isCrashReportsAllowed,
            )
        }
    }

    override fun showSeparateChoices() {
        updateState { value -> value.copy(isChoosingSeparately = true) }
    }

    override fun updateAnalyticsAllowed(
        isAllowed: Boolean,
    ) {
        updateState { value -> value.copy(isAnalyticsAllowed = isAllowed) }
    }

    override fun updateCrashReportsAllowed(
        isAllowed: Boolean,
    ) {
        updateState { value -> value.copy(isCrashReportsAllowed = isAllowed) }
    }
}
