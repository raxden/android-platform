package com.raxdenstudios.platform.cloudsync.data.datasource.remote

import com.google.gson.GsonBuilder
import com.haroldadmin.cnradapter.NetworkResponseAdapterFactory
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.mapper.CloudAccountDtoDataMapperImpl
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.mapper.CloudSaveFailureMapperImpl
import com.raxdenstudios.platform.cloudsync.data.network.gateway.CloudSaveGateway
import com.raxdenstudios.platform.cloudsync.data.network.service.CloudSaveService
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccountInfo
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveInfo
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveWrite
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.RemoteCloudSave
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * The HTTP contract of the account API (`openapi.yaml`) against a [MockWebServer]: the real Retrofit service,
 * gateway and mappers, so headers, status codes and error bodies are checked end to end.
 */
internal class CloudSaveRemoteDataSourceImplTest {

    private val server = MockWebServer()
    private lateinit var dataSource: CloudSaveRemoteDataSourceImpl

    @Before
    fun setUp() {
        server.start()
        val gson = GsonBuilder().excludeFieldsWithoutExposeAnnotation().create()
        val service = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient.Builder().retryOnConnectionFailure(false).build())
            .addCallAdapterFactory(NetworkResponseAdapterFactory())
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(CloudSaveService::class.java)
        dataSource = CloudSaveRemoteDataSourceImpl(
            gateway = CloudSaveGateway(service),
            failureMapper = CloudSaveFailureMapperImpl(),
            accountDtoDataMapper = CloudAccountDtoDataMapperImpl(),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `Given a save in the cloud When it is read Then its bytes, version and schema are returned`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("ETag", "\"42\"")
                .setHeader("X-Save-Schema-Version", "1")
                .setHeader("Content-Type", "application/octet-stream")
                .setBody(Buffer().write(PAYLOAD)),
        )

        val result = dataSource.read()

        val save = (result as Answer.Success).value
        assertEquals(
            RemoteCloudSave(
                payload = PAYLOAD,
                version = CloudSaveVersion(42L),
                schemaVersion = 1,
                updatedAtMillis = null,
            ),
            save,
        )
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/v1/save", request.path)
    }

    @Test
    fun `Given a weak ETag When the save is read Then its version is still read`() = runTest {
        server.enqueue(
            MockResponse().setHeader("ETag", "W/\"7\"").setHeader("X-Save-Schema-Version", "1").setBody("x"),
        )

        val result = dataSource.read()

        assertEquals(CloudSaveVersion(7L), (result as Answer.Success).value?.version)
    }

    @Test
    fun `Given no save yet When it is read Then it is null`() = runTest {
        server.enqueue(errorResponse(404, "save_not_found"))

        assertEquals(Answer.Success(null), dataSource.read())
    }

    @Test
    fun `Given any other 404 When the save is read Then it is a server failure and not an empty cloud`() = runTest {
        val responses = mapOf(
            "unknown route" to errorResponse(404, "not_found"),
            "proxy page" to MockResponse().setResponseCode(404).setHeader("Content-Type", "text/html")
                .setBody("<html>save_not_found</html>"),
            "no body" to MockResponse().setResponseCode(404),
            "another JSON" to MockResponse().setResponseCode(404).setBody("""["save_not_found"]"""),
            "no code" to MockResponse().setResponseCode(404).setBody("""{"message":"save_not_found"}"""),
        )

        responses.forEach { (name, response) ->
            server.enqueue(response)

            val result = dataSource.read()

            assertTrue("$name: $result", (result as? Answer.Failure)?.value is Failure.Network.Server)
        }
    }

    @Test
    fun `Given another status with the code of no save When the save is read Then the status decides`() = runTest {
        server.enqueue(errorResponse(500, "save_not_found"))

        assertTrue((dataSource.read() as Answer.Failure).value is Failure.Network.Server)
    }

    @Test
    fun `Given a 404 When the save or the account is deleted Then it still fails as not found`() = runTest {
        server.enqueue(errorResponse(404, "not_found"))
        server.enqueue(errorResponse(404, "not_found"))

        assertTrue((dataSource.delete() as Answer.Failure).value is Failure.ResourceNotFound)
        assertTrue((dataSource.deleteAccount() as Answer.Failure).value is Failure.ResourceNotFound)
    }

    @Test
    fun `Given a response without ETag When the save is read Then it fails`() = runTest {
        server.enqueue(MockResponse().setHeader("X-Save-Schema-Version", "1").setBody("x"))

        val result = dataSource.read()

        assertTrue((result as Answer.Failure).value is Failure.Network.Unknown)
    }

    @Test
    fun `Given a known version When the save is written Then the conditional headers are sent`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"version":43,"updatedAt":5000}"""))

        val result = dataSource.write(write(expectedVersion = CloudSaveVersion(42L), replace = false))

        assertEquals(Answer.Success(CloudSaveVersion(43L)), result)
        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/v1/save", request.path)
        assertEquals("\"42\"", request.getHeader("If-Match"))
        assertNull(request.getHeader("If-None-Match"))
        assertEquals("1", request.getHeader("X-Save-Schema-Version"))
        assertEquals(SUMMARY, request.getHeader("X-Save-Summary"))
        assertEquals("android", request.getHeader("X-App-Platform"))
        assertEquals("1.23.0", request.getHeader("X-App-Version"))
        assertNull(request.getHeader("X-Save-Replace"))
        assertEquals("application/octet-stream", request.getHeader("Content-Type"))
        assertArrayEquals(PAYLOAD, request.body.readByteArray())
    }

    @Test
    fun `Given no save yet When the save is written Then it asks for no current version`() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setHeader("ETag", "\"1\"").setBody("{}"))

        val result = dataSource.write(write(expectedVersion = null, replace = false))

        assertEquals(Answer.Success(CloudSaveVersion(1L)), result)
        val request = server.takeRequest()
        assertEquals("*", request.getHeader("If-None-Match"))
        assertNull(request.getHeader("If-Match"))
    }

    @Test
    fun `Given a confirmed replace When the save is written Then the replace header is sent`() = runTest {
        server.enqueue(MockResponse().setBody("""{"version":8}"""))

        dataSource.write(write(expectedVersion = CloudSaveVersion(7L), replace = true))

        assertEquals("confirmed", server.takeRequest().getHeader("X-Save-Replace"))
    }

    @Test
    fun `Given each error of the contract When the save is written Then it becomes its typed failure`() = runTest {
        val expected = listOf(
            errorResponse(400, "invalid_payload") to CloudSyncFailure.InvalidRequest::class,
            errorResponse(401, "unauthorized") to Failure.Unauthorized::class,
            errorResponse(409, "newer_schema") to CloudSyncFailure.NewerSchema::class,
            errorResponse(412, "version_conflict") to CloudSyncFailure.VersionConflict::class,
            errorResponse(413, "payload_too_large") to CloudSyncFailure.PayloadTooLarge::class,
            errorResponse(422, "progress_regression") to CloudSyncFailure.DataRegression::class,
            errorResponse(428, "precondition_required") to CloudSyncFailure.PreconditionRequired::class,
            errorResponse(500, "internal") to Failure.Network.Server::class,
        )

        expected.forEach { (response, failureClass) ->
            server.enqueue(response)

            val result = dataSource.write(write(expectedVersion = CloudSaveVersion(1L), replace = false))

            val failure = (result as Answer.Failure).value
            assertEquals(response.status, failureClass, failure::class)
        }
    }

    @Test
    fun `Given the server is busy When the save is written Then Retry-After is kept`() = runTest {
        server.enqueue(errorResponse(429, "rate_limited").setHeader("Retry-After", "30"))
        server.enqueue(errorResponse(503, "unavailable").setHeader("Retry-After", "120"))

        val rateLimited = dataSource.write(write(expectedVersion = null, replace = false))
        val unavailable = dataSource.write(write(expectedVersion = null, replace = false))

        assertEquals(30L, ((rateLimited as Answer.Failure).value as CloudSyncFailure.RateLimited).retryAfterSeconds)
        assertEquals(120L, ((unavailable as Answer.Failure).value as CloudSyncFailure.Unavailable).retryAfterSeconds)
    }

    @Test
    fun `Given an error body that is not JSON When the save is written Then the status still decides`() = runTest {
        server.enqueue(MockResponse().setResponseCode(412).setBody("<html>conflict</html>"))

        val result = dataSource.write(write(expectedVersion = CloudSaveVersion(1L), replace = false))

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.VersionConflict)
    }

    @Test
    fun `Given the server cannot be reached When the save is read Then it is a connection failure`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        val result = dataSource.read()

        assertTrue((result as Answer.Failure).value is Failure.Network.Connection)
    }

    @Test
    fun `Given a save When it is deleted Then DELETE v1 save is sent`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))

        val result = dataSource.delete()

        assertEquals(Answer.Success(Unit), result)
        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/v1/save", request.path)
    }

    @Test
    fun `Given an account When it is read Then its providers and save are mapped`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"uid":"u","providers":["google.com"],"createdAt":100,""" +
                    """"save":{"version":3,"schemaVersion":1,"sizeBytes":2048,"updatedAt":200,"platform":"android"}}""",
            ),
        )

        val result = dataSource.getAccount()

        assertEquals(
            Answer.Success(
                CloudAccountInfo(
                    providers = setOf("google.com"),
                    createdAtMillis = 100L,
                    save = CloudSaveInfo(
                        version = CloudSaveVersion(3L),
                        schemaVersion = 1,
                        sizeBytes = 2048,
                        updatedAtMillis = 200L,
                        platform = "android",
                    ),
                ),
            ),
            result,
        )
        assertEquals("/v1/account", server.takeRequest().path)
    }

    @Test
    fun `Given an account When it is deleted Then DELETE v1 account is sent`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))

        val result = dataSource.deleteAccount()

        assertEquals(Answer.Success(Unit), result)
        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/v1/account", request.path)
    }

    private fun write(
        expectedVersion: CloudSaveVersion?,
        replace: Boolean,
    ) = CloudSaveWrite(
        payload = PAYLOAD,
        schemaVersion = 1,
        summaryHeader = SUMMARY,
        expectedVersion = expectedVersion,
        replace = replace,
        appVersion = "1.23.0",
    )

    private fun errorResponse(
        code: Int,
        error: String,
    ): MockResponse = MockResponse()
        .setResponseCode(code)
        .setHeader("Content-Type", "application/json")
        .setBody("""{"error":"$error","message":"$error"}""")

    private companion object {
        val PAYLOAD = byteArrayOf(31, -117, 8, 0, 1, 2, 3)
        const val SUMMARY = """{"notes":10}"""
    }
}
