package com.raxdenstudios.platform.cloudsync.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.withContext
import java.io.File

internal class CloudSaveBackupLocalDataSourceImpl(
    private val directory: File,
    private val dispatcherProvider: DispatcherProvider,
) : CloudSaveBackupLocalDataSource {

    /** Written to a temporary file first and renamed, so a crash never leaves half a backup. */
    override suspend fun write(
        payload: ByteArray,
    ): Answer<Unit, Failure> = withContext(dispatcherProvider.io) {
        coRunCatching {
            val temporary = File(directory, TEMPORARY_FILE_NAME)
            temporary.writeBytes(payload)
            val current = File(directory, CloudSaveBackupLocalDataSource.FILE_NAME)
            // The previous copy moves to the second slot, so one bad replace never loses the last good backup.
            if (current.exists()) {
                val previous = File(directory, CloudSaveBackupLocalDataSource.PREVIOUS_FILE_NAME)
                check(!previous.exists() || previous.delete()) { "The previous backup could not be deleted" }
                check(current.renameTo(previous)) { "The backup could not be rotated" }
            }
            check(temporary.renameTo(current)) { "The backup could not be renamed" }
        }.thenFailure { error -> error.toUnknownError("Error writing the cloud save backup") }
    }

    private companion object {
        const val TEMPORARY_FILE_NAME = "${CloudSaveBackupLocalDataSource.FILE_NAME}.tmp"
    }
}
