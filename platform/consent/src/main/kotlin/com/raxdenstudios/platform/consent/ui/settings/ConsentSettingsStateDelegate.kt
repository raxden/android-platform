package com.raxdenstudios.platform.consent.ui.settings

import com.raxdenstudios.platform.ui.StateDelegate
import com.raxdenstudios.platform.ui.StateDelegateImpl

/** State transitions of the privacy switches of Settings. */
internal interface ConsentSettingsStateDelegate : StateDelegate<ConsentSettingsUIState> {

    fun updateSwitches(
        switches: ConsentSwitches,
    )
}

internal class ConsentSettingsStateDelegateImpl :
    StateDelegateImpl<ConsentSettingsUIState>(),
    ConsentSettingsStateDelegate {

    override val initialUIState: ConsentSettingsUIState
        get() = ConsentSettingsUIState()

    override fun updateSwitches(
        switches: ConsentSwitches,
    ) {
        updateState { value -> value.copy(switches = switches) }
    }
}
