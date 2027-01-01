package com.raxdenstudios.platform.cloudsync.data.network.interceptor

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.datasource.auth.CloudAuthDataSource
import com.raxdenstudios.platform.cloudsync.domain.model.CloudIdToken
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException

internal class CloudSaveAuthInterceptorTest {

    private val server = MockWebServer()
    private val auth = FakeCloudAuthDataSource()
    private val client = OkHttpClient.Builder().addInterceptor(CloudSaveAuthInterceptor(auth)).build()

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `Given a signed-in account When a request is sent Then it carries the ID token`() {
        server.enqueue(MockResponse().setResponseCode(200))

        execute()

        assertEquals("Bearer token-1", server.takeRequest().getHeader("Authorization"))
        assertEquals(listOf(false), auth.calls)
    }

    @Test
    fun `Given a 401 When a request is sent Then it is sent once more with a fresh token`() {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(200))

        val code = execute()

        assertEquals(200, code)
        assertEquals("Bearer token-1", server.takeRequest().getHeader("Authorization"))
        assertEquals("Bearer token-2", server.takeRequest().getHeader("Authorization"))
        assertEquals(listOf(false, true), auth.calls)
    }

    @Test
    fun `Given a 401 after the refresh When a request is sent Then the 401 is returned without a third try`() {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401))

        val code = execute()

        assertEquals(401, code)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `Given no token When a request is sent Then it fails as a connection error and nothing is sent`() {
        auth.tokens = emptyList()

        assertThrows(IOException::class.java) { execute() }

        assertEquals(0, server.requestCount)
    }

    @Test
    fun `Given the refresh fails after a 401 When a request is sent Then it fails as a connection error`() {
        auth.tokens = listOf("token-1")
        server.enqueue(MockResponse().setResponseCode(401))

        assertThrows(IOException::class.java) { execute() }

        assertEquals(1, server.requestCount)
        assertEquals(listOf(false, true), auth.calls)
    }

    private fun execute(): Int = client.newCall(Request.Builder().url(server.url("/v1/save")).build())
        .execute()
        .use { response -> response.code }

    /** Hand-written: [getIdToken] returns the value class [CloudIdToken]. Each call takes the next token. */
    private class FakeCloudAuthDataSource : CloudAuthDataSource {

        var tokens = listOf("token-1", "token-2")
        val calls = mutableListOf<Boolean>()

        override fun isAvailable(): Answer<Boolean, Failure> = Answer.Success(true)

        override fun observeSession(): Flow<Answer<CloudSession, Failure>> = emptyFlow()

        override suspend fun getSession(): Answer<CloudSession, Failure> = Answer.Success(CloudSession.SignedOut)

        override suspend fun signIn(): Answer<CloudUser, Failure> = Answer.Failure(Failure.Unknown("unused"))

        override suspend fun signInReturning(
            onAccountSelected: () -> Unit,
        ): Answer<CloudUser, Failure> = Answer.Failure(Failure.Unknown("unused"))

        override suspend fun signOut(): Answer<Unit, Failure> = Answer.Success(Unit)

        override suspend fun getIdToken(
            forceRefresh: Boolean,
        ): Answer<CloudIdToken, Failure> {
            val token = tokens.getOrNull(calls.size)
            calls += forceRefresh
            return if (token == null) {
                Answer.Failure(Failure.Unauthorized("no session"))
            } else {
                Answer.Success(CloudIdToken(token))
            }
        }
    }
}
