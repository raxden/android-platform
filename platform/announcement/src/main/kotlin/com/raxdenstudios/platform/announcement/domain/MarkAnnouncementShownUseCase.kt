package com.raxdenstudios.platform.announcement.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.announcement.data.repository.AnnouncementLogRepository
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementOrigin
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import java.time.LocalDate

/**
 * Records an announcement as shown, only after it was posted. A broadcast uses the day and its id; a direct message
 * records nothing.
 */
internal interface MarkAnnouncementShownUseCase : SuspendUseCase<MarkAnnouncementShownUseCase.Params, Unit> {

    data class Params(
        val id: AnnouncementId,
        val day: LocalDate,
        val origin: AnnouncementOrigin,
    )
}

internal class MarkAnnouncementShownUseCaseImpl(
    private val logRepository: AnnouncementLogRepository,
) : MarkAnnouncementShownUseCase {

    override suspend fun invoke(
        params: MarkAnnouncementShownUseCase.Params,
    ): Answer<Unit, Failure> = logRepository.saveShown(
        id = params.id,
        day = params.day,
        origin = params.origin,
    )
}
