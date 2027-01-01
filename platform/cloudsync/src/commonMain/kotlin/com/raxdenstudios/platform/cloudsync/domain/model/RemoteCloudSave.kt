package com.raxdenstudios.platform.cloudsync.domain.model

import kotlin.jvm.JvmInline

/**
 * Version of the cloud save on the server (its `ETag`, `"42"`): sent back in `If-Match` so a write only succeeds if
 * nobody wrote since it was read.
 */
@JvmInline
value class CloudSaveVersion(
    val value: Long,
)

/**
 * The cloud save as `GET /v1/save` returns it: the compressed payload, its [version] and [schemaVersion], and the
 * server time of its last write ([updatedAtMillis], `null` when the header is missing).
 */
internal class RemoteCloudSave(
    val payload: ByteArray,
    val version: CloudSaveVersion,
    val schemaVersion: Int,
    val updatedAtMillis: Long?,
) {

    override fun equals(
        other: Any?,
    ): Boolean = other is RemoteCloudSave &&
        payload.contentEquals(other.payload) &&
        version == other.version &&
        schemaVersion == other.schemaVersion &&
        updatedAtMillis == other.updatedAtMillis

    override fun hashCode(): Int {
        var result = payload.contentHashCode()
        result = HASH_FACTOR * result + version.hashCode()
        result = HASH_FACTOR * result + schemaVersion
        result = HASH_FACTOR * result + (updatedAtMillis?.hashCode() ?: 0)
        return result
    }

    override fun toString(): String =
        "RemoteCloudSave(size=${payload.size}, version=${version.value}, schemaVersion=$schemaVersion)"

    private companion object {
        const val HASH_FACTOR = 31
    }
}

/**
 * What to write with `PUT /v1/save`.
 *
 * @property expectedVersion The version read before (`If-Match`), `null` when the cloud was empty
 * (`If-None-Match: *`).
 * @property summaryHeader The `X-Save-Summary` value of the payload.
 * @property replace The user confirmed a replace that may lower the summary (`X-Save-Replace: confirmed`).
 */
internal class CloudSaveWrite(
    val payload: ByteArray,
    val schemaVersion: Int,
    val summaryHeader: String,
    val expectedVersion: CloudSaveVersion?,
    val replace: Boolean,
    val appVersion: String,
) {

    override fun toString(): String =
        "CloudSaveWrite(size=${payload.size}, schemaVersion=$schemaVersion, expected=${expectedVersion?.value}, " +
            "replace=$replace)"
}

/**
 * What the server holds for the account (`GET /v1/account`): the linked providers (`google.com`…), when it was
 * created and its save, `null` when there is none.
 */
data class CloudAccountInfo(
    val providers: Set<String>,
    val createdAtMillis: Long,
    val save: CloudSaveInfo?,
)

/** The stored cloud save as `GET /v1/account` describes it, without its payload. */
data class CloudSaveInfo(
    val version: CloudSaveVersion?,
    val schemaVersion: Int?,
    val sizeBytes: Int?,
    val updatedAtMillis: Long?,
    val platform: String?,
)
