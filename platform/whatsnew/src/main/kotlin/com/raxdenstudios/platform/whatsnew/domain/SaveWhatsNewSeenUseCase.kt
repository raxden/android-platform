package com.raxdenstudios.platform.whatsnew.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.whatsnew.data.repository.WhatsNewRepository
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion

/**
 * Saves the news of [Params.version] as seen, so they are not shown again. Called when the sheet is closed.
 *
 * Fails when [Params.version] does not start with `x.y.z` or the version cannot be saved.
 */
internal interface SaveWhatsNewSeenUseCase : SuspendUseCase<SaveWhatsNewSeenUseCase.Params, Unit> {

    /** @property version The installed `versionName`, such as `"1.16.0"`; a suffix (`-debug`) is ignored. */
    data class Params(
        val version: String,
    )
}

internal class SaveWhatsNewSeenUseCaseImpl(
    private val repository: WhatsNewRepository,
) : SaveWhatsNewSeenUseCase {

    override suspend fun invoke(
        params: SaveWhatsNewSeenUseCase.Params,
    ): Answer<Unit, Failure> {
        val version = AppVersion.parse(params.version)
            ?: return Answer.Failure(Failure.Unknown("The what's new version \"${params.version}\" is not x.y.z"))
        return repository.saveLastSeen(version)
    }
}
