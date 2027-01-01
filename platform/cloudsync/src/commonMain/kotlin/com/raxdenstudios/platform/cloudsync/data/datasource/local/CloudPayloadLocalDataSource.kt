package com.raxdenstudios.platform.cloudsync.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.withContext

/** The bytes sent to and read from the cloud: the document of the app compressed with gzip. */
internal interface CloudPayloadLocalDataSource {

    suspend fun compress(
        bytes: ByteArray,
    ): Answer<ByteArray, Failure>

    /** Fails with [CloudSyncFailure.MalformedPayload] when [payload] is not gzip. */
    suspend fun decompress(
        payload: ByteArray,
    ): Answer<ByteArray, Failure>
}

internal class CloudPayloadLocalDataSourceImpl(
    private val compressor: CloudSaveCompressor,
    private val dispatcherProvider: DispatcherProvider,
) : CloudPayloadLocalDataSource {

    override suspend fun compress(
        bytes: ByteArray,
    ): Answer<ByteArray, Failure> = withContext(dispatcherProvider.default) {
        coRunCatching { compressor.compress(bytes) }
            .thenFailure { error -> error.toUnknownError("Error compressing the cloud save") }
    }

    override suspend fun decompress(
        payload: ByteArray,
    ): Answer<ByteArray, Failure> = withContext(dispatcherProvider.default) {
        coRunCatching { compressor.decompress(payload) }
            .thenFailure { error -> CloudSyncFailure.MalformedPayload("Malformed cloud save: ${error.message}") }
    }
}
