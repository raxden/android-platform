package com.raxdenstudios.platform.cloudsync.data.datasource.remote

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccountInfo
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveWrite
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.RemoteCloudSave
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * The cloud save on the account API: `GET`, `PUT` and `DELETE /v1/save`, `GET` and `DELETE /v1/account`. Every error of
 * the contract becomes a typed failure.
 */
internal interface CloudSaveRemoteDataSource {

    /**
     * The cloud save, `null` when the account has none (`404` with the code `save_not_found`). Any other `404` is
     * `Failure.Network.Server`.
     */
    suspend fun read(): Answer<RemoteCloudSave?, Failure>

    /**
     * Writes [write] only if the cloud is still at [CloudSaveWrite.expectedVersion] (or still empty); returns the new
     * version. [CloudSyncFailure.VersionConflict] when another device wrote first.
     */
    suspend fun write(
        write: CloudSaveWrite,
    ): Answer<CloudSaveVersion, Failure>

    /** Deletes the cloud save and its copies; the account stays. */
    suspend fun delete(): Answer<Unit, Failure>

    suspend fun getAccount(): Answer<CloudAccountInfo, Failure>

    /** Deletes the account, its save, its copies and its user. */
    suspend fun deleteAccount(): Answer<Unit, Failure>
}
