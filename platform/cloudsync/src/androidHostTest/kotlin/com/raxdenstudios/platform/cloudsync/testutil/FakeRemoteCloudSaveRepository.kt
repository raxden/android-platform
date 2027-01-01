package com.raxdenstudios.platform.cloudsync.testutil

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.repository.RemoteCloudSaveRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccountInfo
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveWrite
import com.raxdenstudios.platform.cloudsync.domain.model.RemoteCloudSave
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Scripted [RemoteCloudSaveRepository]: each call takes the next queued answer (the last one repeats) and records what
 * it was given. A hand-written fake because [write] returns the value class [CloudSaveVersion].
 */
internal class FakeRemoteCloudSaveRepository : RemoteCloudSaveRepository {

    var reads: List<Answer<RemoteCloudSave?, Failure>> = listOf(Answer.Success(null))
    var writeResults: List<Answer<CloudSaveVersion, Failure>> = listOf(Answer.Success(CloudSaveVersion(1L)))
    var deleteResult: Answer<Unit, Failure> = Answer.Success(Unit)
    var accountResult: Answer<CloudAccountInfo, Failure> = Answer.Failure(Failure.Network.Connection("not scripted"))
    var deleteAccountResults: List<Answer<Unit, Failure>> = listOf(Answer.Success(Unit))

    val writes = mutableListOf<CloudSaveWrite>()
    var readCount = 0
    var deleteCount = 0
    var deleteAccountCount = 0

    override suspend fun read(): Answer<RemoteCloudSave?, Failure> = reads[minOf(readCount++, reads.lastIndex)]

    override suspend fun write(
        write: CloudSaveWrite,
    ): Answer<CloudSaveVersion, Failure> {
        val result = writeResults[minOf(writes.size, writeResults.lastIndex)]
        writes += write
        return result
    }

    override suspend fun delete(): Answer<Unit, Failure> {
        deleteCount++
        return deleteResult
    }

    override suspend fun getAccount(): Answer<CloudAccountInfo, Failure> = accountResult

    override suspend fun deleteAccount(): Answer<Unit, Failure> =
        deleteAccountResults[minOf(deleteAccountCount++, deleteAccountResults.lastIndex)]
}
