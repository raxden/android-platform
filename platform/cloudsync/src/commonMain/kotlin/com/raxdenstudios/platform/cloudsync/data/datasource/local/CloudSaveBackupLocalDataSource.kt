package com.raxdenstudios.platform.cloudsync.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * The last data of the device before a sync replaced it: the compressed document, in [FILE_NAME], with the one before
 * it in [PREVIOUS_FILE_NAME]. It can be read back if a replace ever goes wrong on this device.
 *
 * Users already have these files. Their names and their directory never change.
 */
internal interface CloudSaveBackupLocalDataSource {

    suspend fun write(
        payload: ByteArray,
    ): Answer<Unit, Failure>

    companion object {
        const val FILE_NAME = "cloud_save_backup.json.gz"
        const val PREVIOUS_FILE_NAME = "cloud_save_backup.1.json.gz"
    }
}
