package com.raxdenstudios.platform.consent.ui.prompt

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.raxdenstudios.platform.consent.ui.consent.ConsentComponent
import com.raxdenstudios.platform.ui.rememberDefaultScreenState
import org.koin.compose.viewmodel.koinViewModel

/**
 * The question with what it needs outside the screens of the app: its own snackbar, and [onBack] so that going back
 * does not reach the app behind it.
 */
@Composable
internal fun ConsentPromptContent(
    illustration: @Composable () -> Unit,
    onBack: () -> Unit,
) {
    val screenState = rememberDefaultScreenState()
    BackHandler(onBack = onBack)
    Box(modifier = Modifier.fillMaxSize()) {
        ConsentComponent(
            screenState = screenState,
            viewModel = koinViewModel(),
            illustration = illustration,
        ).invoke()
        SnackbarHost(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding(),
            hostState = screenState.snackbarHostState,
        )
    }
}
