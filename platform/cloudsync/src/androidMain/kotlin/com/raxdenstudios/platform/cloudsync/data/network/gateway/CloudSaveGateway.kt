package com.raxdenstudios.platform.cloudsync.data.network.gateway

import com.haroldadmin.cnradapter.NetworkResponse
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.network.model.AccountDto
import com.raxdenstudios.platform.cloudsync.data.network.model.CloudSaveErrorDto
import com.raxdenstudios.platform.cloudsync.data.network.model.SaveWrittenDto
import com.raxdenstudios.platform.cloudsync.data.network.service.CloudSaveService
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

/** A successful response of the account API: its [body] and the [headers] the caller needs (`ETag`…). */
internal class CloudSaveHttpResponse<T>(
    val body: T,
    val headers: Headers,
)

/** A failed call to the account API, before it becomes a domain failure. */
internal sealed interface CloudSaveHttpError {

    val message: String

    /**
     * The server answered [code] with the error code [errorCode] of its body (`version_conflict`…), `null` when the
     * body was not an `Error`. [retryAfterSeconds] comes from `Retry-After`.
     */
    data class Status(
        val code: Int,
        val errorCode: String?,
        val retryAfterSeconds: Long?,
        override val message: String,
    ) : CloudSaveHttpError

    /** The server could not be reached. */
    data class Connection(
        override val message: String,
    ) : CloudSaveHttpError

    /** Anything else (a body that could not be read, an unexpected error). */
    data class Unknown(
        override val message: String,
    ) : CloudSaveHttpError
}

/**
 * Wraps [CloudSaveService]: every call returns its body and headers, or a [CloudSaveHttpError] with the HTTP status,
 * the error code of the body and `Retry-After`. Still DTOs and bytes; the remote data source maps them.
 */
internal class CloudSaveGateway(
    private val service: CloudSaveService,
) {

    suspend fun getSave(): Answer<CloudSaveHttpResponse<ByteArray>, CloudSaveHttpError> =
        service.getSave().toAnswer(GET_SAVE) { body -> body.use { responseBody -> responseBody.bytes() } }

    suspend fun putSave(
        headers: Map<String, String>,
        payload: ByteArray,
    ): Answer<CloudSaveHttpResponse<SaveWrittenDto>, CloudSaveHttpError> =
        service.putSave(headers, payload.toRequestBody(OCTET_STREAM)).toAnswer(PUT_SAVE) { body -> body }

    suspend fun deleteSave(): Answer<CloudSaveHttpResponse<Unit>, CloudSaveHttpError> =
        service.deleteSave().toAnswer(DELETE_SAVE) { }

    suspend fun getAccount(): Answer<CloudSaveHttpResponse<AccountDto>, CloudSaveHttpError> =
        service.getAccount().toAnswer(GET_ACCOUNT) { body -> body }

    suspend fun deleteAccount(): Answer<CloudSaveHttpResponse<Unit>, CloudSaveHttpError> =
        service.deleteAccount().toAnswer(DELETE_ACCOUNT) { }

    private fun <S : Any, T> NetworkResponse<S, CloudSaveErrorDto>.toAnswer(
        call: String,
        transform: (S) -> T,
    ): Answer<CloudSaveHttpResponse<T>, CloudSaveHttpError> = when (this) {
        is NetworkResponse.Success -> Answer.Success(CloudSaveHttpResponse(transform(body), headers))
        is NetworkResponse.ServerError -> Answer.Failure(toStatus(call, code, body, headers))
        is NetworkResponse.NetworkError -> Answer.Failure(CloudSaveHttpError.Connection("$call: ${error.message}"))
        is NetworkResponse.UnknownError -> Answer.Failure(toUnknown(call, code, headers, error))
    }

    private fun toStatus(
        call: String,
        code: Int?,
        body: CloudSaveErrorDto?,
        headers: Headers?,
    ): CloudSaveHttpError = if (code == null) {
        CloudSaveHttpError.Unknown("$call: no status")
    } else {
        CloudSaveHttpError.Status(
            code = code,
            errorCode = body?.error,
            retryAfterSeconds = headers?.retryAfterSeconds(),
            message = "$call: $code ${body?.error.orEmpty()} ${body?.message.orEmpty()}".trim(),
        )
    }

    /** An error status whose body was not an `Error` is still a status; a success that could not be read is not. */
    private fun toUnknown(
        call: String,
        code: Int?,
        headers: Headers?,
        error: Throwable,
    ): CloudSaveHttpError = if (code != null && code !in SUCCESS_CODES) {
        CloudSaveHttpError.Status(
            code = code,
            errorCode = null,
            retryAfterSeconds = headers?.retryAfterSeconds(),
            message = "$call: $code",
        )
    } else {
        CloudSaveHttpError.Unknown("$call: ${error.message}")
    }

    /** `Retry-After` in seconds; HTTP dates and negative values are ignored. */
    private fun Headers.retryAfterSeconds(): Long? =
        get(HEADER_RETRY_AFTER)?.trim()?.toLongOrNull()?.takeIf { seconds -> seconds >= 0 }

    private companion object {
        const val GET_SAVE = "GET /v1/save"
        const val PUT_SAVE = "PUT /v1/save"
        const val DELETE_SAVE = "DELETE /v1/save"
        const val GET_ACCOUNT = "GET /v1/account"
        const val DELETE_ACCOUNT = "DELETE /v1/account"
        const val HEADER_RETRY_AFTER = "Retry-After"
        val SUCCESS_CODES = 200..299
        val OCTET_STREAM = "application/octet-stream".toMediaType()
    }
}
