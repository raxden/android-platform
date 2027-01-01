package com.raxdenstudios.platform.cloudsync.data.datasource.remote

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.flatMap
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.mapper.CloudAccountDtoDataMapper
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.mapper.CloudSaveFailureMapper
import com.raxdenstudios.platform.cloudsync.data.network.gateway.CloudSaveGateway
import com.raxdenstudios.platform.cloudsync.data.network.gateway.CloudSaveHttpError
import com.raxdenstudios.platform.cloudsync.data.network.gateway.CloudSaveHttpResponse
import com.raxdenstudios.platform.cloudsync.data.network.model.SaveWrittenDto
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccountInfo
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveWrite
import com.raxdenstudios.platform.cloudsync.domain.model.RemoteCloudSave
import com.raxdenstudios.platform.core.domain.model.Failure
import okhttp3.Headers

internal class CloudSaveRemoteDataSourceImpl(
    private val gateway: CloudSaveGateway,
    private val failureMapper: CloudSaveFailureMapper,
    private val accountDtoDataMapper: CloudAccountDtoDataMapper,
) : CloudSaveRemoteDataSource {

    override suspend fun read(): Answer<RemoteCloudSave?, Failure> = when (val response = gateway.getSave()) {
        is Answer.Success -> toRemoteSave(response.value)
        is Answer.Failure -> toEmptyOrFailure(response.value)
    }

    override suspend fun write(
        write: CloudSaveWrite,
    ): Answer<CloudSaveVersion, Failure> = gateway.putSave(headersOf(write), write.payload)
        .thenFailure { error -> failureMapper.toFailure(error) }
        .flatMap { response -> toWrittenVersion(response) }

    override suspend fun delete(): Answer<Unit, Failure> = gateway.deleteSave()
        .then { }
        .thenFailure { error -> failureMapper.toFailure(error) }

    override suspend fun getAccount(): Answer<CloudAccountInfo, Failure> = gateway.getAccount()
        .then { response -> accountDtoDataMapper.toAccountInfo(response.body) }
        .thenFailure { error -> failureMapper.toFailure(error) }

    override suspend fun deleteAccount(): Answer<Unit, Failure> = gateway.deleteAccount()
        .then { }
        .thenFailure { error -> failureMapper.toFailure(error) }

    /**
     * Only a `404` with the code [ERROR_SAVE_NOT_FOUND] says that the account has no save. Any other `404` (a wrong
     * route, the page of a proxy) is a problem of the server: taken for an empty cloud, it would sign the device out or
     * upload over nothing.
     */
    private fun toEmptyOrFailure(
        error: CloudSaveHttpError,
    ): Answer<RemoteCloudSave?, Failure> {
        val failure = failureMapper.toFailure(error)
        return when {
            failure !is Failure.ResourceNotFound -> Answer.Failure(failure)
            (error as? CloudSaveHttpError.Status)?.errorCode == ERROR_SAVE_NOT_FOUND -> Answer.Success(null)
            else -> Answer.Failure(Failure.Network.Server(failure.message))
        }
    }

    private fun toRemoteSave(
        response: CloudSaveHttpResponse<ByteArray>,
    ): Answer<RemoteCloudSave?, Failure> {
        val version = response.headers.versionOrNull()
        val schemaVersion = response.headers[HEADER_SCHEMA_VERSION]?.trim()?.toIntOrNull()
        return if (version == null || schemaVersion == null) {
            Answer.Failure(Failure.Network.Unknown("GET /v1/save: no $HEADER_ETAG or $HEADER_SCHEMA_VERSION"))
        } else {
            Answer.Success(
                RemoteCloudSave(
                    payload = response.body,
                    version = version,
                    schemaVersion = schemaVersion,
                    updatedAtMillis = response.headers[HEADER_UPDATED_AT]?.trim()?.toLongOrNull(),
                ),
            )
        }
    }

    private fun toWrittenVersion(
        response: CloudSaveHttpResponse<SaveWrittenDto>,
    ): Answer<CloudSaveVersion, Failure> {
        val version = response.body.version?.let(::CloudSaveVersion) ?: response.headers.versionOrNull()
        return if (version != null) {
            Answer.Success(version)
        } else {
            Answer.Failure(Failure.Network.Unknown("PUT /v1/save: no version"))
        }
    }

    private fun headersOf(
        write: CloudSaveWrite,
    ): Map<String, String> = buildMap {
        val expectedVersion = write.expectedVersion
        if (expectedVersion != null) {
            put(HEADER_IF_MATCH, "\"${expectedVersion.value}\"")
        } else {
            put(HEADER_IF_NONE_MATCH, ANY_VERSION)
        }
        put(HEADER_SCHEMA_VERSION, write.schemaVersion.toString())
        put(HEADER_SUMMARY, write.summaryHeader)
        if (write.replace) put(HEADER_REPLACE, REPLACE_CONFIRMED)
        put(HEADER_APP_PLATFORM, PLATFORM_ANDROID)
        put(HEADER_APP_VERSION, write.appVersion)
    }

    /** The version in `ETag`: `"42"`, a weak `W/"42"` or a bare `42`. */
    private fun Headers.versionOrNull(): CloudSaveVersion? = get(HEADER_ETAG)
        ?.trim()
        ?.removePrefix(WEAK_PREFIX)
        ?.trim('"')
        ?.toLongOrNull()
        ?.let(::CloudSaveVersion)

    private companion object {
        const val ERROR_SAVE_NOT_FOUND = "save_not_found"
        const val HEADER_ETAG = "ETag"
        const val HEADER_IF_MATCH = "If-Match"
        const val HEADER_IF_NONE_MATCH = "If-None-Match"
        const val HEADER_SCHEMA_VERSION = "X-Save-Schema-Version"
        const val HEADER_SUMMARY = "X-Save-Summary"
        const val HEADER_REPLACE = "X-Save-Replace"
        const val HEADER_UPDATED_AT = "X-Save-Updated-At"
        const val HEADER_APP_PLATFORM = "X-App-Platform"
        const val HEADER_APP_VERSION = "X-App-Version"
        const val ANY_VERSION = "*"
        const val REPLACE_CONFIRMED = "confirmed"
        const val PLATFORM_ANDROID = "android"
        const val WEAK_PREFIX = "W/"
    }
}
