package com.raxdenstudios.platform.consent.ui.gate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCase
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Tells [ConsentGate] what to draw. It outlives a rotation, so the content is drawn again at once. */
internal class ConsentGateViewModel(
    observeConsentStateUseCase: ObserveConsentStateUseCase,
) : ViewModel() {

    val status: StateFlow<ConsentGateStatus> = observeConsentStateUseCase(ObserveConsentStateUseCase.Params)
        .map { answer -> toStatus(answer) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ConsentGateStatus.UNKNOWN)

    // Collection stays off when the state cannot be read, so the app can open without asking.
    private fun toStatus(
        answer: Answer<ConsentState, Failure>,
    ): ConsentGateStatus = when (answer.getValueOrNull()?.isPending) {
        true -> ConsentGateStatus.PENDING
        else -> ConsentGateStatus.OPEN
    }
}

internal enum class ConsentGateStatus {
    /** Not known yet: nothing is drawn. */
    UNKNOWN,

    /** The user has to answer before the app opens. */
    PENDING,

    /** The app opens. */
    OPEN,
}
