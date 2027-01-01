package com.raxdenstudios.platform.cloudsync.di

import android.content.Context
import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.auth.domain.GetIdTokenUseCase
import com.raxdenstudios.platform.auth.domain.ObserveAuthSessionUseCase
import com.raxdenstudios.platform.auth.domain.SignInReturningUserWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignInWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignOutUseCase
import com.raxdenstudios.platform.auth.domain.model.AuthIdToken
import com.raxdenstudios.platform.auth.domain.model.AuthSession
import com.raxdenstudios.platform.auth.domain.model.AuthUser
import com.raxdenstudios.platform.auth.domain.model.AuthUserId
import com.raxdenstudios.platform.cloudsync.CloudSyncConfig
import com.raxdenstudios.platform.cloudsync.CloudSyncSwitch
import com.raxdenstudios.platform.cloudsync.data.datasource.local.GzipCloudSaveCompressor
import com.raxdenstudios.platform.cloudsync.document.CloudDocument
import com.raxdenstudios.platform.cloudsync.document.CloudDocumentStore
import com.raxdenstudios.platform.cloudsync.domain.ObserveCloudAccountUseCase
import com.raxdenstudios.platform.cloudsync.domain.ObserveCloudSyncEventsUseCase
import com.raxdenstudios.platform.cloudsync.domain.ResolveCloudSyncDecisionUseCase
import com.raxdenstudios.platform.cloudsync.domain.SyncCloudSaveUseCase
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccount
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncChoice
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDirection
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncErrorReason
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncEvent
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncState
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudDocumentStore
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import kotlin.time.Clock
import kotlin.time.Instant

/** The library as an app loads it, with only the account, the switch, the store and the server replaced. */
@RunWith(RobolectricTestRunner::class)
internal class CloudSyncEndToEndTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val server = MockWebServer()
    private val store = FakeCloudDocumentStore(notes = setOf("local"))
    private var boundStore: CloudDocumentStore = store
    private val clock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(NOW)
    }
    private lateinit var koinApplication: KoinApplication

    @Before
    fun setUp() {
        server.start()
        koinApplication = createKoin()
    }

    @After
    fun tearDown() {
        koinApplication.close()
        server.shutdown()
    }

    @Test
    fun `Given an empty cloud When it syncs Then the compressed document is uploaded and the version stored`() =
        runTest {
            server.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":"not_found","message":"none"}"""))
            server.enqueue(MockResponse().setHeader("ETag", "\"1\"").setBody("""{"version":1,"updatedAt":5}"""))

            val result = sync()

            assertEquals(CloudSyncDirection.UP, (result as Answer.Success).value.direction)
            assertEquals("GET /v1/save", server.takeRequest().line())
            val put = server.takeRequest()
            assertEquals("PUT /v1/save", put.line())
            assertEquals("Bearer token", put.getHeader("Authorization"))
            assertEquals("*", put.getHeader("If-None-Match"))
            assertEquals("""{"notes":1}""", put.getHeader("X-Save-Summary"))
            assertEquals("1|local", gunzip(put.body))
            val record = context.getSharedPreferences("cloud_save", Context.MODE_PRIVATE)
            assertEquals("uid-1", record.getString("owner_uid", null))
            assertEquals(1L, record.getLong("version", 0L))
            assertEquals(NOW, record.getLong("last_synced_at", 0L))
            assertEquals(NOW, store.stamps.first().savedAtMillis)
            val device = context.getSharedPreferences("cloud_save_device", Context.MODE_PRIVATE)
            assertEquals(device.getString("device_id", null), store.stamps.first().deviceId.value)
        }

    @Test
    fun `Given content on both sides When the user takes the cloud Then the device is backed up before`() = runTest {
        server.enqueue(cloudSave("1|cloud"))
        server.enqueue(cloudSave("1|cloud"))

        val first = sync()

        assertTrue((first as Answer.Failure).value is CloudSyncFailure.DecisionRequired)
        assertEquals(setOf("local"), store.notes)

        koinApplication.koin.get<ResolveCloudSyncDecisionUseCase>()
            .invoke(ResolveCloudSyncDecisionUseCase.Params(CloudSyncChoice.USE_CLOUD))

        assertEquals(setOf("cloud"), store.notes)
        val backup = File(context.filesDir, "cloud_save_backup.json.gz").readBytes()
        assertEquals("1|local", GzipCloudSaveCompressor().decompress(backup).decodeToString())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `Given a payload that is not gzip When it syncs Then nothing is written over it`() = runTest {
        server.enqueue(cloudSave("").setBody("not gzip"))

        val result = sync()

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.MalformedPayload)
        assertEquals(1, server.requestCount)
        assertEquals(setOf("local"), store.notes)
    }

    @Test
    fun `Given a store that throws in decode When it syncs Then the sync ends as failed`() = runTest {
        boundStore = object : CloudDocumentStore by store {
            override suspend fun decode(
                bytes: ByteArray,
            ) = error("boom")
        }
        server.enqueue(cloudSave("1|cloud"))

        assertFailedSync { result -> assertTrue(result is CloudSyncFailure.MalformedPayload) }
    }

    @Test
    fun `Given a store that throws in encode When it syncs Then the sync ends as failed`() = runTest {
        boundStore = object : CloudDocumentStore by store {
            override suspend fun encode(
                document: CloudDocument,
            ) = error("boom")
        }
        server.enqueue(MockResponse().setResponseCode(404))

        assertFailedSync { result -> assertTrue(result is Failure.Unknown) }
    }

    /** The failure, the event and the state. Only the read reached the server. */
    private suspend fun assertFailedSync(
        assertFailure: (Failure) -> Unit,
    ) {
        val koin = koinApplication.koin
        koin.get<ObserveCloudSyncEventsUseCase>().invoke(ObserveCloudSyncEventsUseCase.Params).test {
            assertFailure((sync() as Answer.Failure).value)

            val event = CloudSyncEvent.Failed(CloudSyncTrigger.MANUAL, CloudSyncErrorReason.MERGE_ERROR)
            assertEquals(Answer.Success(event), awaitItem())
        }
        val account = koin.get<ObserveCloudAccountUseCase>().invoke(ObserveCloudAccountUseCase.Params).first()
        val state = ((account as Answer.Success).value as CloudAccount.SignedIn).sync
        assertEquals(CloudSyncState.Error(CloudSyncErrorReason.MERGE_ERROR, lastSyncedAtMillis = null), state)
        assertEquals(1, server.requestCount)
    }

    private suspend fun sync() = koinApplication.koin.get<SyncCloudSaveUseCase>()
        .invoke(SyncCloudSaveUseCase.Params(CloudSyncTrigger.MANUAL))

    private fun cloudSave(
        document: String,
    ): MockResponse = MockResponse()
        .setHeader("ETag", "\"7\"")
        .setHeader("X-Save-Schema-Version", "1")
        .setBody(Buffer().write(GzipCloudSaveCompressor().compress(document.encodeToByteArray())))

    private fun gunzip(
        body: Buffer,
    ): String = GzipCloudSaveCompressor().decompress(body.readByteArray()).decodeToString()

    private fun RecordedRequest.line(): String = "$method $path"

    private fun createKoin(): KoinApplication {
        val app = module {
            single<DispatcherProvider> { TestDispatcherProvider() }
            single<CloudSyncSwitch> {
                object : CloudSyncSwitch {
                    override suspend fun isEnabled() = Answer.Success(true)
                }
            }
            factory<CloudDocumentStore> { boundStore }
            single<ObserveAuthSessionUseCase> {
                mockk { every { this@mockk.invoke(any()) } returns flowOf(Answer.Success(AuthSession.SignedIn(user))) }
            }
            single<GetIdTokenUseCase> {
                mockk { coEvery { this@mockk.invoke(any()) } returns Answer.Success(AuthIdToken("token")) }
            }
            single<SignInWithGoogleUseCase> { mockk() }
            single<SignInReturningUserWithGoogleUseCase> { mockk() }
            single<SignOutUseCase> { mockk() }
        }
        val config = CloudSyncConfig(baseUrl = server.url("/").toString(), isAccountAvailable = true, clock = clock)
        return koinApplication {
            androidContext(context)
            modules(app)
            modules(CloudSyncDILibrary(config).getModules().map { module -> module.get() })
        }
    }

    private companion object {
        const val NOW = 1_234L
        val user = AuthUser(uid = AuthUserId("uid-1"), email = null, displayName = null, providers = emptySet())
    }
}
