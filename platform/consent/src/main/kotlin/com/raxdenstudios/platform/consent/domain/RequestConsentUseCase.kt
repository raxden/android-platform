package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.ui.prompt.ConsentPrompt
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Asks for the data consent when the user has to be asked, and suspends until the answer is saved. When nobody has to
 * be asked it returns at once and shows nothing.
 *
 * The question covers the whole activity on screen, with the theme of the app, and the screen adds nothing to its UI.
 * It can be called from any dispatcher and from the `init` of a ViewModel: it waits for the activity. After a rotation
 * the question is shown again. Going back sends the app to the background, and the question is still there later.
 *
 * ## Setup
 *
 * Register [com.raxdenstudios.platform.consent.di.ConsentDILibrary] and
 * [com.raxdenstudios.platform.consent.initializer.ConsentInitializer].
 *
 * ## Usage
 *
 * Call it from the ViewModel of the first screen, and open the app when it returns. Otherwise the first screens start
 * behind the question, and their events are lost:
 *
 * ```kotlin
 * private fun openApp() = safeLaunch {
 *     requestConsentUseCase(RequestConsentUseCase.Params)
 *     updateReady(true)
 * }
 * ```
 *
 * Do not keep the splash on screen until it returns: the activity draws nothing meanwhile, not even the question.
 *
 * [Answer.Failure] means that the state could not be read or the question could not be shown. Collection stays as it
 * was and the app can go on.
 */
interface RequestConsentUseCase : SuspendUseCase<RequestConsentUseCase.Params, Unit> {

    data object Params
}

/** It must be a singleton: [mutex] keeps two calls at the same time from showing two questions. */
internal class RequestConsentUseCaseImpl(
    private val observeConsentStateUseCase: ObserveConsentStateUseCase,
    private val prompt: ConsentPrompt,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : RequestConsentUseCase {

    private val mutex = Mutex()

    override suspend fun invoke(
        params: RequestConsentUseCase.Params,
    ): Answer<Unit, Failure> = withContext(mainDispatcher) {
        mutex.withLock {
            val state = observeState().first()
            if (state.isPending()) ask() else state.then { }
        }
    }

    // The first one to arrive ends the other: the saved answer takes the question away.
    private suspend fun ask(): Answer<Unit, Failure> = merge(
        observeState().filterNot { state -> state.isPending() }.map { state -> state.then { } },
        flow { emit(prompt.show()) },
    ).first()

    private fun observeState(): Flow<Answer<ConsentState, Failure>> =
        observeConsentStateUseCase(ObserveConsentStateUseCase.Params)

    private fun Answer<ConsentState, Failure>.isPending(): Boolean = getValueOrNull()?.isPending == true
}
