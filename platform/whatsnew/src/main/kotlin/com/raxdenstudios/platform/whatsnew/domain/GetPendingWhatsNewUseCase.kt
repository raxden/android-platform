package com.raxdenstudios.platform.whatsnew.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.whatsnew.data.repository.WhatsNewRepository
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion
import com.raxdenstudios.platform.whatsnew.domain.model.InstalledApp
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewCatalog
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewCatalogRules
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewRelease

/**
 * The release whose news have to be shown now, or null when there is nothing to show. It does not show anything:
 * an app can call it to close its other prompts before the what's new sheet appears.
 *
 * Only the newest release of the catalog with a version newer than the last one the user saw and not newer than the
 * installed one is returned. When it answers null it has already saved the installed version as seen (a fresh
 * install, no release in that range, or the sheet turned off), except when the installed version is the one already
 * saved. When it answers a release nothing is saved yet: the version is saved when the sheet is closed.
 *
 * Fails when the installed version or the saved one cannot be read, when the switch that turns the sheet off fails,
 * or when the version cannot be saved. Then nothing is shown.
 *
 * ```kotlin
 * getPendingWhatsNewUseCase(GetPendingWhatsNewUseCase.Params).onSuccess { release ->
 *     if (release != null) closeOtherPrompts()
 * }
 * ```
 */
interface GetPendingWhatsNewUseCase : SuspendUseCase<GetPendingWhatsNewUseCase.Params, WhatsNewRelease?> {

    data object Params
}

/**
 * @param catalog The news of every release, given by the app.
 * @param isEnabled The switch that turns the sheet off. It is read only when there is a release to show.
 */
internal class GetPendingWhatsNewUseCaseImpl(
    private val repository: WhatsNewRepository,
    private val catalog: WhatsNewCatalog,
    private val isEnabled: suspend () -> Boolean,
) : GetPendingWhatsNewUseCase {

    override suspend fun invoke(
        params: GetPendingWhatsNewUseCase.Params,
    ): Answer<WhatsNewRelease?, Failure> = repository.getInstalledApp().coFlatMap { installedApp ->
        repository.getLastSeen().coFlatMap { lastSeen -> resolve(installedApp, lastSeen) }
    }

    private suspend fun resolve(
        installedApp: InstalledApp,
        lastSeen: AppVersion?,
    ): Answer<WhatsNewRelease?, Failure> = when {
        lastSeen == null && installedApp.isFreshInstall -> saveAsSeen(installedApp)
        lastSeen == installedApp.version -> Answer.Success(null)
        else -> findRelease(installedApp, lastSeen ?: AppVersion.ZERO)
    }

    private suspend fun findRelease(
        installedApp: InstalledApp,
        lastSeen: AppVersion,
    ): Answer<WhatsNewRelease?, Failure> {
        val release = WhatsNewCatalogRules.newestInRange(catalog, lastSeen, installedApp.version)
            ?: return saveAsSeen(installedApp)
        return readIsEnabled().coFlatMap { enabled ->
            if (enabled) Answer.Success(release) else saveAsSeen(installedApp)
        }
    }

    private suspend fun readIsEnabled(): Answer<Boolean, Failure> = coRunCatching { isEnabled() }
        .thenFailure { error -> error.toUnknownError("Error reading whether what's new is enabled") }

    private suspend fun saveAsSeen(
        installedApp: InstalledApp,
    ): Answer<WhatsNewRelease?, Failure> = repository.saveLastSeen(installedApp.version).then { null }
}
