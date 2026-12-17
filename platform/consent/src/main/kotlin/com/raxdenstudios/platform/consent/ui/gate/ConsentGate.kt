package com.raxdenstudios.platform.consent.ui.gate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.raxdenstudios.platform.consent.ui.consent.ConsentComponent
import com.raxdenstudios.platform.consent.ui.consent.view.ConsentIllustration
import com.raxdenstudios.platform.ui.ScreenState
import org.koin.compose.viewmodel.koinViewModel

/**
 * Asks for the data consent before it draws [content].
 *
 * While the user has to answer, the question takes the whole screen and [content] is not composed, so no screen of
 * the app starts and none of its events is lost. Nothing is drawn until the state is known, a moment after the
 * start. When the state cannot be read, [content] is drawn and collection stays off.
 *
 * ## Setup
 *
 * Register [com.raxdenstudios.platform.consent.di.ConsentDILibrary] and
 * [com.raxdenstudios.platform.consent.initializer.ConsentInitializer].
 *
 * ## Usage
 *
 * Wrap the content of the first activity, inside the theme of the app: the question takes its colours from
 * `MaterialTheme`.
 *
 * ```kotlin
 * ConsentGate(screenState = screenState) {
 *     NavHost(...)
 * }
 * ```
 *
 * @param modifier applied to the question, not to [content].
 * @param illustration picture above the title; a muted shield by default.
 */
@Composable
fun ConsentGate(
    screenState: ScreenState,
    modifier: Modifier = Modifier,
    illustration: @Composable () -> Unit = { ConsentIllustration() },
    content: @Composable () -> Unit,
) {
    val viewModel: ConsentGateViewModel = koinViewModel()
    val status by viewModel.status.collectAsStateWithLifecycle()
    when (status) {
        ConsentGateStatus.UNKNOWN -> Unit

        ConsentGateStatus.PENDING -> ConsentComponent(
            modifier = modifier,
            screenState = screenState,
            viewModel = koinViewModel(),
            illustration = illustration,
        ).invoke()

        ConsentGateStatus.OPEN -> content()
    }
}
