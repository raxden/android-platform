package com.raxdenstudios.platform.cloudsync.data.network.interceptor

import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.platform.cloudsync.data.datasource.auth.CloudAuthDataSource
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/**
 * Adds `Authorization: Bearer <ID token>` to every request of the account API. Firebase returns its cached
 * token while it is valid; when the server still answers `401` (the token expired or was revoked in between), the
 * token is refreshed once ([CloudAuthDataSource.getIdToken] with `forceRefresh`) and the request sent again. Only a
 * `401` after a successful refresh reaches the caller (and signs the device out). A token that cannot be read, first or
 * on refresh, fails the call with an [IOException], which the caller sees as a connection failure and retries later:
 * a Firebase hiccup never signs the user out.
 *
 * OkHttp runs interceptors on its own threads, never on the main thread, so waiting for the token there is safe. The
 * token is never logged: the logging interceptor redacts the header.
 */
internal class CloudSaveAuthInterceptor(
    private val cloudAuthDataSource: CloudAuthDataSource,
) : Interceptor {

    override fun intercept(
        chain: Interceptor.Chain,
    ): Response {
        val request = chain.request()
        val response = chain.proceed(request.withToken(readToken(forceRefresh = false)))
        return if (response.code == HTTP_UNAUTHORIZED) {
            // The cached token may have expired: one more try with a fresh one. A 401 after that reaches the caller
            // (the account is gone); a refresh that fails is a connection error, never a sign-out.
            response.close()
            chain.proceed(request.withToken(readToken(forceRefresh = true)))
        } else {
            response
        }
    }

    /** The ID token, or an [IOException] (a connection failure for the caller) when it cannot be read. */
    private fun readToken(
        forceRefresh: Boolean,
    ): String = runBlocking { cloudAuthDataSource.getIdToken(forceRefresh) }.getValueOrNull()?.value
        ?: throw IOException("No ID token for the account API (forceRefresh=$forceRefresh)")

    private fun Request.withToken(
        token: String,
    ): Request = newBuilder().header(HEADER_AUTHORIZATION, "$BEARER $token").build()

    companion object {

        /** Header carrying the token; HTTP logging redacts it. */
        const val HEADER_AUTHORIZATION = "Authorization"

        private const val BEARER = "Bearer"
        private const val HTTP_UNAUTHORIZED = 401
    }
}
