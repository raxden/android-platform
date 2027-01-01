package com.raxdenstudios.platform.cloudsync.data.network.model

import com.google.gson.annotations.Expose
import com.google.gson.annotations.SerializedName

/*
 * The names are declared because the app may be minified: the rules of Gson keep a field that has only @Expose, but let
 * R8 rename it, and then nothing in the JSON would match.
 */

/** `Error` of the account API: a machine-readable [error] code (`version_conflict`…) and a [message] for logs. */
internal data class CloudSaveErrorDto(
    @Expose @SerializedName("error") val error: String? = null,
    @Expose @SerializedName("message") val message: String? = null,
)

/** `SaveWritten`: the version and server time of a `PUT /v1/save` that succeeded. */
internal data class SaveWrittenDto(
    @Expose @SerializedName("version") val version: Long? = null,
    @Expose @SerializedName("updatedAt") val updatedAt: Long? = null,
)

/** `Account` of `GET /v1/account`. */
internal data class AccountDto(
    @Expose @SerializedName("uid") val uid: String? = null,
    @Expose @SerializedName("providers") val providers: List<String>? = null,
    @Expose @SerializedName("createdAt") val createdAt: Long? = null,
    @Expose @SerializedName("save") val save: AccountSaveDto? = null,
)

/** The `save` of [AccountDto], `null` when the account has no save. */
internal data class AccountSaveDto(
    @Expose @SerializedName("version") val version: Long? = null,
    @Expose @SerializedName("schemaVersion") val schemaVersion: Int? = null,
    @Expose @SerializedName("sizeBytes") val sizeBytes: Int? = null,
    @Expose @SerializedName("updatedAt") val updatedAt: Long? = null,
    @Expose @SerializedName("platform") val platform: String? = null,
)
