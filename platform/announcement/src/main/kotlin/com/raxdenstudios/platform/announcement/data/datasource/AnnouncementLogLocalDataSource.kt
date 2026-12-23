package com.raxdenstudios.platform.announcement.data.datasource

import android.content.SharedPreferences
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.announcement.AnnouncementStorage
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementLog
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import java.time.LocalDate

/**
 * The [AnnouncementLog], stored in the module's `SharedPreferences` file ([AnnouncementStorage]). A stored value that
 * cannot be read (a wrong type, an invalid id in the list) is read as empty, never as a failure, so a corrupt file
 * never blocks every announcement. Writes are committed synchronously, so they are durable before the FCM callback
 * returns, and return a [Failure] when the commit is not persisted.
 */
internal interface AnnouncementLogLocalDataSource {

    suspend fun read(): Answer<AnnouncementLog, Failure>

    /** Records that the broadcast [id] was shown on [day]: sets the day and appends the id, keeping the last ones. */
    suspend fun saveBroadcastShown(
        id: AnnouncementId,
        day: LocalDate,
    ): Answer<Unit, Failure>
}

internal class AnnouncementLogLocalDataSourceImpl(
    private val sharedPreferences: SharedPreferences,
) : AnnouncementLogLocalDataSource {

    override suspend fun read(): Answer<AnnouncementLog, Failure> = coRunCatching {
        AnnouncementLog(
            lastBroadcastDay = readLastBroadcastDay(),
            shownIds = readShownIds(),
        )
    }.thenFailure { error -> error.toUnknownError("Error reading the announcement log") }

    override suspend fun saveBroadcastShown(
        id: AnnouncementId,
        day: LocalDate,
    ): Answer<Unit, Failure> = coRunCatching {
        val shownIds = (readShownIds() - id + id).takeLast(AnnouncementStorage.MAX_SHOWN_IDS)
        commitOrThrow {
            putLong(AnnouncementStorage.LAST_BROADCAST_DAY_KEY, day.toEpochDay())
            putString(AnnouncementStorage.SHOWN_IDS_KEY, shownIds.toStoredValue())
        }
    }.thenFailure { error -> error.toUnknownError("Error saving an announcement shown") }

    /**
     * Writes [action] synchronously with `commit()` so it is durable before the FCM callback returns, and throws when
     * the commit reports `false` so the caller's `coRunCatching` maps it to a [Failure.Unknown].
     */
    private inline fun commitOrThrow(
        action: SharedPreferences.Editor.() -> Unit,
    ) {
        val committed = sharedPreferences.edit().apply(action).commit()
        check(committed) { COMMIT_FAILED_MESSAGE }
    }

    // A value of another type throws ClassCastException: it is read as "never shown".
    private fun readLastBroadcastDay(): LocalDate? = runCatching {
        if (sharedPreferences.contains(AnnouncementStorage.LAST_BROADCAST_DAY_KEY)) {
            LocalDate.ofEpochDay(sharedPreferences.getLong(AnnouncementStorage.LAST_BROADCAST_DAY_KEY, 0L))
        } else {
            null
        }
    }.getOrNull()

    // A value of another type, or one with an invalid id, is corrupt: it is read as an empty list.
    private fun readShownIds(): List<AnnouncementId> {
        val stored = runCatching { sharedPreferences.getString(AnnouncementStorage.SHOWN_IDS_KEY, null) }.getOrNull()
        if (stored.isNullOrEmpty()) return emptyList()
        val ids = stored.split(AnnouncementStorage.SHOWN_IDS_SEPARATOR).map(AnnouncementId::of)
        return if (ids.all { id -> id != null }) ids.filterNotNull() else emptyList()
    }

    private fun List<AnnouncementId>.toStoredValue(): String =
        joinToString(AnnouncementStorage.SHOWN_IDS_SEPARATOR) { id -> id.value }

    private companion object {
        const val COMMIT_FAILED_MESSAGE = "SharedPreferences commit returned false"
    }
}
