package com.raxdenstudios.platform.whatsnew.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.whatsnew.data.repository.WhatsNewRepository
import com.raxdenstudios.platform.whatsnew.domain.model.InstalledApp
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewRelease
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewResult
import com.raxdenstudios.platform.whatsnew.ui.WhatsNewTracker
import com.raxdenstudios.platform.whatsnew.ui.prompt.WhatsNewPrompt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Shows the news of the installed version once after an update, and suspends until the user closes the sheet. When
 * there is nothing to show it returns at once and shows nothing.
 *
 * The sheet covers the activity on screen, with the theme of the app, and the screen adds nothing to its UI. It can be
 * called from any dispatcher and from the `init` of a ViewModel: it waits for an activity. After a rotation the sheet
 * is shown again. The installed version is saved as seen only when the sheet is closed (button, swipe or back), so a
 * process killed with the sheet open shows it again on the next start. Two calls at the same time show one sheet: the
 * second one waits for the first and then finds nothing to show. The `whatsnew_shown` event is logged when the
 * sheet is on screen, once per call, and the `whatsnew_closed` event when the user closes it.
 *
 * ## Setup
 *
 * Register [com.raxdenstudios.platform.whatsnew.di.WhatsNewDILibrary] and
 * [com.raxdenstudios.platform.whatsnew.initializer.WhatsNewInitializer].
 *
 * ## Usage
 *
 * Call it from the ViewModel of the first screen, after the other questions that must come first, such as the data
 * consent:
 *
 * ```kotlin
 * private fun openApp() = safeLaunch {
 *     requestConsentUseCase(RequestConsentUseCase.Params)
 *     launchWhatsNewUseCase(LaunchWhatsNewUseCase.Params).onSuccess { result ->
 *         if (result.isShown) skipOtherPrompts()
 *     }
 * }
 * ```
 *
 * [Answer.Failure] means that the versions could not be read or saved, or the sheet could not be shown, for example
 * because `WhatsNewInitializer` is not declared. Nothing is saved, so it is tried again on the next start, and the app
 * can go on.
 */
interface LaunchWhatsNewUseCase : SuspendUseCase<LaunchWhatsNewUseCase.Params, WhatsNewResult> {

    data object Params
}

/**
 * It must be a singleton: [mutex] keeps two calls at the same time from showing two sheets.
 *
 * @param repository Gives the installed version, which is saved when the sheet is closed (not the release version:
 * the user saw everything up to the installed one).
 */
internal class LaunchWhatsNewUseCaseImpl(
    private val getPendingWhatsNewUseCase: GetPendingWhatsNewUseCase,
    private val saveWhatsNewSeenUseCase: SaveWhatsNewSeenUseCase,
    private val repository: WhatsNewRepository,
    private val prompt: WhatsNewPrompt,
    private val tracker: WhatsNewTracker,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : LaunchWhatsNewUseCase {

    private val mutex = Mutex()

    override suspend fun invoke(
        params: LaunchWhatsNewUseCase.Params,
    ): Answer<WhatsNewResult, Failure> = withContext(mainDispatcher) {
        mutex.withLock {
            getPendingWhatsNewUseCase(GetPendingWhatsNewUseCase.Params).coFlatMap { release ->
                if (release == null) Answer.Success(notShown) else show(release)
            }
        }
    }

    // The installed version is read before showing, so a failure there shows nothing.
    private suspend fun show(
        release: WhatsNewRelease,
    ): Answer<WhatsNewResult, Failure> = repository.getInstalledApp().coFlatMap { installedApp ->
        // Tracked when the sheet is on screen, once per launch: not after a rotation, nor when it cannot be shown.
        prompt.show(release) { tracker.shown(release.version) }.coFlatMap { method ->
            tracker.closed(release.version, method)
            saveAsSeen(installedApp).then { WhatsNewResult(isShown = true, version = release.version) }
        }
    }

    private suspend fun saveAsSeen(
        installedApp: InstalledApp,
    ): Answer<Unit, Failure> = saveWhatsNewSeenUseCase(
        SaveWhatsNewSeenUseCase.Params(version = installedApp.version.toString()),
    )

    private companion object {
        val notShown = WhatsNewResult(isShown = false, version = null)
    }
}
