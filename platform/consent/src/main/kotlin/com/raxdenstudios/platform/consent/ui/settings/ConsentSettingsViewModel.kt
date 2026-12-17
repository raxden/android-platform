package com.raxdenstudios.platform.consent.ui.settings

import androidx.lifecycle.ViewModel
import com.raxdenstudios.commons.android.ext.safeLaunch
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.commons.core.ext.onFailure
import com.raxdenstudios.platform.consent.domain.ObserveConsentStateUseCase
import com.raxdenstudios.platform.consent.domain.SaveConsentUseCase
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.ui.ActionDelegate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

/** Shows what the app may collect and saves each switch as soon as it changes. */
internal class ConsentSettingsViewModel(
    private val observeConsentStateUseCase: ObserveConsentStateUseCase,
    private val saveConsentUseCase: SaveConsentUseCase,
    private val stateDelegate: ConsentSettingsStateDelegate,
) : ViewModel(),
    ConsentSettingsStateDelegate by stateDelegate,
    ActionDelegate<ConsentSettingsAction> {

    private val saveMutex = Mutex()

    init {
        loadSwitches()
    }

    private fun loadSwitches() = safeLaunch {
        observeConsent().collect { consent -> updateSwitches(consent.toSwitches()) }
    }

    // Null when the consent cannot be read: the switches are hidden.
    private fun observeConsent(): Flow<Consent?> = observeConsentStateUseCase(ObserveConsentStateUseCase.Params)
        .map { answer -> answer.getValueOrNull()?.consent }

    private fun Consent?.toSwitches(): ConsentSwitches = when (this) {
        null -> ConsentSwitches.Unknown
        else -> ConsentSwitches.Known(isAnalyticsAllowed = analytics, isCrashReportsAllowed = crashReports)
    }

    override fun onAction(
        action: ConsentSettingsAction,
    ) {
        when (action) {
            is ConsentSettingsAction.OnAnalyticsChanged -> onAnalyticsChanged(action.isAllowed)
            is ConsentSettingsAction.OnCrashReportsChanged -> onCrashReportsChanged(action.isAllowed)
        }
    }

    private fun onAnalyticsChanged(
        isAllowed: Boolean,
    ) = save { consent -> consent.copy(analytics = isAllowed) }

    private fun onCrashReportsChanged(
        isAllowed: Boolean,
    ) = save { consent -> consent.copy(crashReports = isAllowed) }

    // One at a time: each switch starts from what the one before it saved.
    private fun save(
        change: (Consent) -> Consent,
    ) {
        safeLaunch {
            saveMutex.withLock {
                observeConsent().first()
                    ?.let { consent -> saveConsentUseCase(SaveConsentUseCase.Params(change(consent))) }
                    ?.onFailure { failure -> Timber.w("Unable to save the data consent: ${failure.message}") }
            }
        }
    }
}
