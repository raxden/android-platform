package com.raxdenstudios.platform.consent.ui.consent

import androidx.lifecycle.ViewModel
import com.raxdenstudios.commons.android.ext.safeLaunch
import com.raxdenstudios.commons.android.provider.StringProvider
import com.raxdenstudios.commons.core.ext.getValueOrDefault
import com.raxdenstudios.commons.core.ext.onFailure
import com.raxdenstudios.commons.core.ext.onSuccess
import com.raxdenstudios.platform.consent.R
import com.raxdenstudios.platform.consent.domain.GetConsentOptionsUseCase
import com.raxdenstudios.platform.consent.domain.SaveConsentUseCase
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentOptions
import com.raxdenstudios.platform.ui.ActionDelegate
import com.raxdenstudios.platform.ui.EventDelegate
import kotlinx.coroutines.sync.Mutex
import timber.log.Timber

/** Event channel of [ConsentViewModel]. */
internal typealias ConsentEventDelegate = EventDelegate<ConsentUIEvent>

/** Action channel of [ConsentViewModel]. */
internal typealias ConsentActionDelegate = ActionDelegate<ConsentAction>

/**
 * Asks whether the app may collect usage statistics and crash reports. It only saves the answer:
 * `RequestConsentUseCase` watches it and takes the question away.
 */
internal class ConsentViewModel(
    private val privacyPolicyUrl: String,
    private val getConsentOptionsUseCase: GetConsentOptionsUseCase,
    private val saveConsentUseCase: SaveConsentUseCase,
    private val stringProvider: StringProvider,
    private val tracker: ConsentTracker,
    private val stateDelegate: ConsentStateDelegate,
    private val eventDelegate: ConsentEventDelegate,
) : ViewModel(),
    ConsentStateDelegate by stateDelegate,
    ConsentEventDelegate by eventDelegate,
    ConsentActionDelegate {

    // Locked by the first answer and only freed when it cannot be saved, so a double tap does not answer twice.
    private val answerMutex = Mutex()

    init {
        loadOptions()
    }

    private fun loadOptions() = safeLaunch {
        getConsentOptionsUseCase(GetConsentOptionsUseCase.Params)
            .getValueOrDefault(ConsentOptions())
            .let { options ->
                updateOptions(
                    canChooseSeparately = options.canChooseSeparately,
                    isAnalyticsAllowed = options.isAnalyticsOn,
                    isCrashReportsAllowed = options.isCrashReportsOn,
                )
            }
    }

    override fun onAction(
        action: ConsentAction,
    ) {
        when (action) {
            ConsentAction.OnAcceptClicked -> onAcceptClicked()
            ConsentAction.OnRejectClicked -> onRejectClicked()
            ConsentAction.OnChooseSeparatelyClicked -> onChooseSeparatelyClicked()
            is ConsentAction.OnAnalyticsChanged -> onAnalyticsChanged(action.isAllowed)
            is ConsentAction.OnCrashReportsChanged -> onCrashReportsChanged(action.isAllowed)
            ConsentAction.OnSaveClicked -> onSaveClicked()
            ConsentAction.OnPrivacyPolicyClicked -> onPrivacyPolicyClicked()
        }
    }

    private fun onAcceptClicked() = save(Consent.granted)

    private fun onRejectClicked() = save(Consent.denied)

    private fun onChooseSeparatelyClicked() = showSeparateChoices()

    private fun onAnalyticsChanged(
        isAllowed: Boolean,
    ) = updateAnalyticsAllowed(isAllowed)

    private fun onCrashReportsChanged(
        isAllowed: Boolean,
    ) = updateCrashReportsAllowed(isAllowed)

    private fun onSaveClicked() = save(
        Consent(
            analytics = uiState.value.isAnalyticsAllowed,
            crashReports = uiState.value.isCrashReportsAllowed,
        ),
    )

    // Tracked after saving: until then analytics is off and the event would be lost.
    private fun save(
        consent: Consent,
    ) {
        if (!answerMutex.tryLock()) return
        safeLaunch {
            var isSaved = false
            try {
                saveConsentUseCase(SaveConsentUseCase.Params(consent))
                    .onSuccess { isSaved = true }
                    .onSuccess { tracker.answered(consent.analytics, consent.crashReports) }
                    .onFailure { failure -> Timber.w("Unable to save the data consent: ${failure.message}") }
            } finally {
                if (!isSaved) answerMutex.unlock()
            }
        }
    }

    private fun onPrivacyPolicyClicked() = emitEvent(
        ConsentUIEvent.NavigateToUrl(
            url = privacyPolicyUrl,
            errorMessage = stringProvider.getString(R.string.consent_open_link_error),
        ),
    )
}
