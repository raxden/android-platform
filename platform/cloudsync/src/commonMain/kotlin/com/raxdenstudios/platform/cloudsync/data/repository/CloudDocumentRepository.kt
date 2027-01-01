package com.raxdenstudios.platform.cloudsync.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudDeviceIdLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudPayloadLocalDataSource
import com.raxdenstudios.platform.cloudsync.document.CloudDocument
import com.raxdenstudios.platform.cloudsync.document.CloudDocumentStamp
import com.raxdenstudios.platform.cloudsync.document.CloudDocumentStore
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.withContext

/**
 * The [CloudDocumentStore] of the app, with the id of this device in every stamp and gzip around its bytes. A store
 * that throws becomes a failure; only a cancellation goes through. Its bytes are read and written on
 * [DispatcherProvider.default].
 */
internal interface CloudDocumentRepository {

    suspend fun export(
        appVersion: String,
        savedAtMillis: Long,
    ): Answer<CloudDocument, Failure>

    /** The data on the device, to upload in place of [cloud]. */
    suspend fun exportOver(
        cloud: CloudDocument,
        appVersion: String,
        savedAtMillis: Long,
    ): Answer<CloudDocument, Failure>

    suspend fun merge(
        document: CloudDocument,
        appVersion: String,
        savedAtMillis: Long,
    ): Answer<CloudDocument, Failure>

    suspend fun replace(
        document: CloudDocument,
        appVersion: String,
        savedAtMillis: Long,
    ): Answer<CloudDocument, Failure>

    /** [document] as the compressed payload to upload or to back up. */
    suspend fun encode(
        document: CloudDocument,
    ): Answer<ByteArray, Failure>

    /** The document in the compressed [payload]. [CloudSyncFailure.MalformedPayload] when the store throws. */
    suspend fun decode(
        payload: ByteArray,
    ): Answer<CloudDocument, Failure>

    /** Tells the store that the cloud holds [document]. */
    suspend fun onSynced(
        document: CloudDocument,
    ): Answer<Unit, Failure>
}

internal class CloudDocumentRepositoryImpl(
    private val cloudDocumentStore: CloudDocumentStore,
    private val cloudDeviceIdLocalDataSource: CloudDeviceIdLocalDataSource,
    private val cloudPayloadLocalDataSource: CloudPayloadLocalDataSource,
    private val dispatcherProvider: DispatcherProvider,
) : CloudDocumentRepository {

    override suspend fun export(
        appVersion: String,
        savedAtMillis: Long,
    ): Answer<CloudDocument, Failure> = stamp(appVersion, savedAtMillis)
        .coFlatMap { stamp -> guarded("Error exporting the data") { cloudDocumentStore.export(stamp) } }

    override suspend fun exportOver(
        cloud: CloudDocument,
        appVersion: String,
        savedAtMillis: Long,
    ): Answer<CloudDocument, Failure> = stamp(appVersion, savedAtMillis)
        .coFlatMap { stamp -> guarded("Error exporting the data") { cloudDocumentStore.exportOver(cloud, stamp) } }

    override suspend fun merge(
        document: CloudDocument,
        appVersion: String,
        savedAtMillis: Long,
    ): Answer<CloudDocument, Failure> = stamp(appVersion, savedAtMillis)
        .coFlatMap { stamp -> guarded("Error merging the cloud save") { cloudDocumentStore.merge(document, stamp) } }

    override suspend fun replace(
        document: CloudDocument,
        appVersion: String,
        savedAtMillis: Long,
    ): Answer<CloudDocument, Failure> = stamp(appVersion, savedAtMillis)
        .coFlatMap { stamp -> guarded("Error replacing the data") { cloudDocumentStore.replace(document, stamp) } }

    override suspend fun encode(
        document: CloudDocument,
    ): Answer<ByteArray, Failure> = withContext(dispatcherProvider.default) {
        guarded("Error encoding the cloud save") { cloudDocumentStore.encode(document) }
            .coFlatMap { bytes -> cloudPayloadLocalDataSource.compress(bytes) }
    }

    override suspend fun decode(
        payload: ByteArray,
    ): Answer<CloudDocument, Failure> = withContext(dispatcherProvider.default) {
        cloudPayloadLocalDataSource.decompress(payload).coFlatMap { bytes ->
            guarded(
                onError = { error -> CloudSyncFailure.MalformedPayload("Malformed cloud save: ${error.message}") },
                call = { cloudDocumentStore.decode(bytes) },
            )
        }
    }

    override suspend fun onSynced(
        document: CloudDocument,
    ): Answer<Unit, Failure> = guarded("Error keeping the synced document") { cloudDocumentStore.onSynced(document) }

    private suspend fun <T> guarded(
        message: String,
        call: suspend () -> Answer<T, Failure>,
    ): Answer<T, Failure> = guarded(onError = { error -> error.toUnknownError(message) }, call = call)

    /** [call], with an exception as the failure of [onError]. A cancellation is thrown again. */
    private suspend fun <T> guarded(
        onError: (Throwable) -> Failure,
        call: suspend () -> Answer<T, Failure>,
    ): Answer<T, Failure> = when (val result = coRunCatching { call() }) {
        is Answer.Success -> result.value
        is Answer.Failure -> Answer.Failure(onError(result.value))
    }

    private suspend fun stamp(
        appVersion: String,
        savedAtMillis: Long,
    ): Answer<CloudDocumentStamp, Failure> = when (val deviceId = cloudDeviceIdLocalDataSource.getDeviceId()) {
        is Answer.Failure -> deviceId
        is Answer.Success -> Answer.Success(CloudDocumentStamp(deviceId.value, appVersion, savedAtMillis))
    }
}
