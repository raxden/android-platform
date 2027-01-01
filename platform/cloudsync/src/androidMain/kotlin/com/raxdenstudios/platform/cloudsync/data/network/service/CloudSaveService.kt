package com.raxdenstudios.platform.cloudsync.data.network.service

import com.haroldadmin.cnradapter.NetworkResponse
import com.raxdenstudios.platform.cloudsync.data.network.model.AccountDto
import com.raxdenstudios.platform.cloudsync.data.network.model.CloudSaveErrorDto
import com.raxdenstudios.platform.cloudsync.data.network.model.SaveWrittenDto
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HeaderMap
import retrofit2.http.PUT

/**
 * The account API of the app, under the `baseUrl` of its `CloudSyncConfig`. The `Authorization` header is added by
 * `CloudSaveAuthInterceptor`. The save travels as `application/octet-stream` (the document compressed with gzip)
 * without `Content-Encoding`.
 */
internal interface CloudSaveService {

    @GET("v1/save")
    suspend fun getSave(): NetworkResponse<ResponseBody, CloudSaveErrorDto>

    /** [headers]: `If-Match` or `If-None-Match`, `X-Save-Schema-Version`, `X-Save-Summary`, `X-App-*`… */
    @PUT("v1/save")
    suspend fun putSave(
        @HeaderMap headers: Map<String, String>,
        @Body payload: RequestBody,
    ): NetworkResponse<SaveWrittenDto, CloudSaveErrorDto>

    @DELETE("v1/save")
    suspend fun deleteSave(): NetworkResponse<Unit, CloudSaveErrorDto>

    @GET("v1/account")
    suspend fun getAccount(): NetworkResponse<AccountDto, CloudSaveErrorDto>

    @DELETE("v1/account")
    suspend fun deleteAccount(): NetworkResponse<Unit, CloudSaveErrorDto>
}
