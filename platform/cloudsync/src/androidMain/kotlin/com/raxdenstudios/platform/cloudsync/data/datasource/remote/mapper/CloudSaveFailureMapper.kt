package com.raxdenstudios.platform.cloudsync.data.datasource.remote.mapper

import com.raxdenstudios.platform.cloudsync.data.network.gateway.CloudSaveHttpError
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Maps a failed call of the account API to a [Failure], by HTTP status: every error of
 * the contract has its own [CloudSyncFailure]; `401` is `Failure.Unauthorized` (the token was already refreshed
 * once), `404` is `Failure.ResourceNotFound`, any other status is `Failure.Network.Client` or `Server`, and no
 * connection is `Failure.Network.Connection`.
 */
internal interface CloudSaveFailureMapper {

    fun toFailure(
        error: CloudSaveHttpError,
    ): Failure
}

internal class CloudSaveFailureMapperImpl : CloudSaveFailureMapper {

    override fun toFailure(
        error: CloudSaveHttpError,
    ): Failure = when (error) {
        is CloudSaveHttpError.Status -> toFailure(error)
        is CloudSaveHttpError.Connection -> Failure.Network.Connection(error.message)
        is CloudSaveHttpError.Unknown -> Failure.Network.Unknown(error.message)
    }

    @Suppress("CyclomaticComplexMethod") // One branch per status of the contract.
    private fun toFailure(
        error: CloudSaveHttpError.Status,
    ): Failure = when (error.code) {
        HTTP_BAD_REQUEST -> CloudSyncFailure.InvalidRequest(error.message)
        HTTP_UNAUTHORIZED -> Failure.Unauthorized(error.message)
        HTTP_NOT_FOUND -> Failure.ResourceNotFound(error.message)
        HTTP_CONFLICT -> CloudSyncFailure.NewerSchema(error.message)
        HTTP_PRECONDITION_FAILED -> CloudSyncFailure.VersionConflict(error.message)
        HTTP_PAYLOAD_TOO_LARGE -> CloudSyncFailure.PayloadTooLarge(error.message)
        HTTP_UNPROCESSABLE -> CloudSyncFailure.DataRegression(error.message)
        HTTP_PRECONDITION_REQUIRED -> CloudSyncFailure.PreconditionRequired(error.message)
        HTTP_TOO_MANY_REQUESTS -> CloudSyncFailure.RateLimited(error.retryAfterSeconds, error.message)
        HTTP_UNAVAILABLE -> CloudSyncFailure.Unavailable(error.retryAfterSeconds, error.message)
        in CLIENT_ERRORS -> Failure.Network.Client(error.message)
        in SERVER_ERRORS -> Failure.Network.Server(error.message)
        else -> Failure.Network.Unknown(error.message)
    }

    private companion object {
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_NOT_FOUND = 404
        const val HTTP_CONFLICT = 409
        const val HTTP_PRECONDITION_FAILED = 412
        const val HTTP_PAYLOAD_TOO_LARGE = 413
        const val HTTP_UNPROCESSABLE = 422
        const val HTTP_PRECONDITION_REQUIRED = 428
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val HTTP_UNAVAILABLE = 503
        val CLIENT_ERRORS = 400..499
        val SERVER_ERRORS = 500..599
    }
}
