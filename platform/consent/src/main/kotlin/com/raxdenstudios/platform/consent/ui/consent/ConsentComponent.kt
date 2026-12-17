package com.raxdenstudios.platform.consent.ui.consent

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import com.raxdenstudios.platform.consent.ui.consent.view.ConsentContent
import com.raxdenstudios.platform.consent.ui.consent.view.ConsentIllustration
import com.raxdenstudios.platform.ui.Component
import com.raxdenstudios.platform.ui.ScreenState

/**
 * Full screen that asks for the data consent in place of the app. Apps normally use
 * [com.raxdenstudios.platform.consent.ui.gate.ConsentGate], which shows it only when the user has to be asked.
 */
class ConsentComponent(
    modifier: Modifier = Modifier,
    screenState: ScreenState,
    viewModel: ConsentViewModel,
    private val illustration: @Composable () -> Unit = { ConsentIllustration() },
) : Component<ConsentUIState, ConsentUIEvent>(
    modifier = modifier,
    screenState = screenState,
    viewModel = viewModel,
) {

    @Composable
    override fun Content(
        uiState: ConsentUIState,
    ) {
        ConsentContent(
            uiState = uiState,
            onAction = onAction,
            illustration = illustration,
        )
    }

    override suspend fun handleUIEvent(
        uiEvent: ConsentUIEvent,
    ) {
        when (uiEvent) {
            is ConsentUIEvent.NavigateToUrl -> openUrl(uiEvent)
        }
    }

    private suspend fun openUrl(
        uiEvent: ConsentUIEvent.NavigateToUrl,
    ) {
        try {
            navigator.navigate(Intent(Intent.ACTION_VIEW, uiEvent.url.toUri()))
        } catch (_: ActivityNotFoundException) {
            screenState.showSnackBar(uiEvent.errorMessage)
        }
    }
}
