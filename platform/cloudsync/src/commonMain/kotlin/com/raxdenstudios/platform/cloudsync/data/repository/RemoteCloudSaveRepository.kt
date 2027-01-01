package com.raxdenstudios.platform.cloudsync.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.CloudSaveRemoteDataSource
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccountInfo
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveWrite
import com.raxdenstudios.platform.cloudsync.domain.model.RemoteCloudSave
import com.raxdenstudios.platform.core.domain.model.Failure

/** The cloud save and the account on the account API ([CloudSaveRemoteDataSource]). */
internal interface RemoteCloudSaveRepository {

    suspend fun read(): Answer<RemoteCloudSave?, Failure>

    suspend fun write(
        write: CloudSaveWrite,
    ): Answer<CloudSaveVersion, Failure>

    suspend fun delete(): Answer<Unit, Failure>

    suspend fun getAccount(): Answer<CloudAccountInfo, Failure>

    suspend fun deleteAccount(): Answer<Unit, Failure>
}

internal class RemoteCloudSaveRepositoryImpl(
    private val cloudSaveRemoteDataSource: CloudSaveRemoteDataSource,
) : RemoteCloudSaveRepository {

    override suspend fun read(): Answer<RemoteCloudSave?, Failure> = cloudSaveRemoteDataSource.read()

    override suspend fun write(
        write: CloudSaveWrite,
    ): Answer<CloudSaveVersion, Failure> = cloudSaveRemoteDataSource.write(write)

    override suspend fun delete(): Answer<Unit, Failure> = cloudSaveRemoteDataSource.delete()

    override suspend fun getAccount(): Answer<CloudAccountInfo, Failure> = cloudSaveRemoteDataSource.getAccount()

    override suspend fun deleteAccount(): Answer<Unit, Failure> = cloudSaveRemoteDataSource.deleteAccount()
}
