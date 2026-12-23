package com.raxdenstudios.platform.announcement.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.announcement.data.datasource.AnnouncementLogLocalDataSource
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementLog
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementOrigin
import com.raxdenstudios.platform.core.domain.model.Failure
import java.time.LocalDate

/**
 * The broadcasts already shown on this device ([AnnouncementLog]): the last day one was shown and the last ids. Only
 * broadcasts are recorded: a direct message skips the one a day limit and the id dedup, so it is never stored.
 */
internal interface AnnouncementLogRepository {

    suspend fun read(): Answer<AnnouncementLog, Failure>

    /**
     * Records that [id] was shown on [day]. For [AnnouncementOrigin.Broadcast] it sets the day and appends the id,
     * keeping the last 50; for [AnnouncementOrigin.Direct] it stores nothing and succeeds.
     */
    suspend fun saveShown(
        id: AnnouncementId,
        day: LocalDate,
        origin: AnnouncementOrigin,
    ): Answer<Unit, Failure>
}

internal class AnnouncementLogRepositoryImpl(
    private val localDataSource: AnnouncementLogLocalDataSource,
) : AnnouncementLogRepository {

    override suspend fun read(): Answer<AnnouncementLog, Failure> = localDataSource.read()

    override suspend fun saveShown(
        id: AnnouncementId,
        day: LocalDate,
        origin: AnnouncementOrigin,
    ): Answer<Unit, Failure> = when (origin) {
        AnnouncementOrigin.Broadcast -> localDataSource.saveBroadcastShown(id, day)
        AnnouncementOrigin.Direct -> Answer.Success(Unit)
    }
}
