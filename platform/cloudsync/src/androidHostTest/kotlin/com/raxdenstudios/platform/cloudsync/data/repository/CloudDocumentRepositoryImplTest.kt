package com.raxdenstudios.platform.cloudsync.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudDeviceIdLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudPayloadLocalDataSourceImpl
import com.raxdenstudios.platform.cloudsync.data.datasource.local.GzipCloudSaveCompressor
import com.raxdenstudios.platform.cloudsync.document.CloudDeviceId
import com.raxdenstudios.platform.cloudsync.document.CloudDocument
import com.raxdenstudios.platform.cloudsync.document.CloudDocumentStamp
import com.raxdenstudios.platform.cloudsync.document.CloudDocumentStore
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudDocument
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudDocumentStore
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.zip.GZIPInputStream
import kotlin.coroutines.ContinuationInterceptor

internal class CloudDocumentRepositoryImplTest {

    private val store = FakeCloudDocumentStore(notes = setOf("local"))
    private var deviceId: Answer<CloudDeviceId, Failure> = Answer.Success(CloudDeviceId("device-1"))

    private val repository = createRepository(store)

    @Test
    fun `Given the device id When exporting, merging or replacing Then the store gets it in the stamp`() = runTest {
        val cloud = FakeCloudDocument(notes = setOf("cloud"))

        repository.export(appVersion = "1.0.0", savedAtMillis = 1L)
        repository.merge(cloud, appVersion = "1.0.0", savedAtMillis = 2L)
        assertEquals(setOf("local", "cloud"), store.notes)
        repository.replace(cloud, appVersion = "1.0.0", savedAtMillis = 3L)
        assertEquals(setOf("cloud"), store.notes)

        assertEquals(
            listOf(1L, 2L, 3L).map { millis -> CloudDocumentStamp(CloudDeviceId("device-1"), "1.0.0", millis) },
            store.stamps,
        )
    }

    @Test
    fun `Given a synced document When the store is told Then it gets that document and its failure is returned`() =
        runTest {
            val document = FakeCloudDocument(notes = setOf("a"))
            val failure = Failure.Unknown("disk")
            val failing = createRepository(
                object : CloudDocumentStore by store {
                    override suspend fun onSynced(
                        document: CloudDocument,
                    ): Answer<Unit, Failure> = Answer.Failure(failure)
                },
            )

            assertEquals(Answer.Success(Unit), repository.onSynced(document))
            assertEquals(listOf<CloudDocument>(document), store.synced)
            assertEquals(Answer.Failure(failure), failing.onSynced(document))
        }

    @Test
    fun `Given a store without save ids When exporting over the cloud Then it is a plain export`() = runTest {
        val cloud = FakeCloudDocument(notes = setOf("cloud"))

        val result = repository.exportOver(cloud, appVersion = "1.0.0", savedAtMillis = 1L)

        assertEquals(repository.export(appVersion = "1.0.0", savedAtMillis = 1L), result)
        assertEquals(setOf("local"), store.notes)
    }

    @Test
    fun `Given the device id cannot be read When merging Then it fails and the store is not called`() = runTest {
        deviceId = Answer.Failure(Failure.Unknown("disk"))

        val result = repository.merge(FakeCloudDocument(), appVersion = "1.0.0", savedAtMillis = 1L)

        assertEquals(Answer.Failure(Failure.Unknown("disk")), result)
        assertTrue(store.stamps.isEmpty())
    }

    @Test
    fun `Given a document When encoded Then the bytes of the store are compressed with gzip`() = runTest {
        val result = repository.encode(FakeCloudDocument(notes = setOf("b", "a")))

        val payload = (result as Answer.Success).value
        assertEquals("1|a,b", GZIPInputStream(payload.inputStream()).readBytes().decodeToString())
    }

    @Test
    fun `Given a compressed payload When decoded Then the store reads the plain bytes`() = runTest {
        val document = FakeCloudDocument(notes = setOf("a", "b"))
        val payload = (repository.encode(document) as Answer.Success).value

        assertEquals(Answer.Success(document), repository.decode(payload))
    }

    @Test
    fun `Given bytes that are not gzip When decoded Then fails with MalformedPayload`() = runTest {
        val result = repository.decode(byteArrayOf(1))

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.MalformedPayload)
    }

    @Test
    fun `Given the store fails When encoding or decoding Then its failure is returned`() = runTest {
        val failure = Failure.Unknown("bad document")
        val failingStore: CloudDocumentStore = mockk()
        coEvery { failingStore.encode(any()) } returns Answer.Failure(failure)
        coEvery { failingStore.decode(any()) } returns Answer.Failure(failure)
        val failing = createRepository(failingStore)

        assertEquals(Answer.Failure(failure), failing.encode(FakeCloudDocument()))
        assertEquals(Answer.Failure(failure), failing.decode(GzipCloudSaveCompressor().compress(byteArrayOf(1))))
    }

    @Test
    fun `Given a caller on another dispatcher When encoding or decoding Then the store runs on default`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler, name = "default")
        val dispatcherProvider: DispatcherProvider = mockk { every { default } returns dispatcher }
        val used = mutableListOf<ContinuationInterceptor?>()
        val recording = object : CloudDocumentStore by store {
            override suspend fun encode(
                document: CloudDocument,
            ): Answer<ByteArray, Failure> {
                used += currentCoroutineContext()[ContinuationInterceptor]
                return store.encode(document)
            }

            override suspend fun decode(
                bytes: ByteArray,
            ): Answer<CloudDocument, Failure> {
                used += currentCoroutineContext()[ContinuationInterceptor]
                return store.decode(bytes)
            }
        }
        val repository = createRepository(recording, dispatcherProvider)

        val payload = (repository.encode(FakeCloudDocument(notes = setOf("a"))) as Answer.Success).value
        repository.decode(payload)

        assertEquals(listOf<ContinuationInterceptor?>(dispatcher, dispatcher), used)
    }

    @Test
    fun `Given a store that throws When decoding Then fails with MalformedPayload`() = runTest {
        val repository = createRepository(throwingStore(IllegalStateException("boom")))

        val result = repository.decode(GzipCloudSaveCompressor().compress(byteArrayOf(1)))

        assertEquals(Answer.Failure(CloudSyncFailure.MalformedPayload("Malformed cloud save: boom")), result)
    }

    @Test
    fun `Given a store that throws When encoding or using the data Then fails with an unknown failure`() = runTest {
        val repository = createRepository(throwingStore(IllegalStateException("boom")))
        val document = FakeCloudDocument()

        val results = listOf(
            repository.encode(document),
            repository.export(appVersion = "1.0.0", savedAtMillis = 1L),
            repository.exportOver(document, appVersion = "1.0.0", savedAtMillis = 1L),
            repository.merge(document, appVersion = "1.0.0", savedAtMillis = 1L),
            repository.replace(document, appVersion = "1.0.0", savedAtMillis = 1L),
            repository.onSynced(document),
        )

        results.forEach { result -> assertTrue((result as Answer.Failure).value is Failure.Unknown) }
    }

    @Test
    fun `Given a store that is cancelled When it is called Then the cancellation is thrown`() = runTest {
        val repository = createRepository(throwingStore(CancellationException("cancelled")))
        val document = FakeCloudDocument()
        val calls = listOf<suspend () -> Any>(
            { repository.encode(document) },
            { repository.decode(GzipCloudSaveCompressor().compress(byteArrayOf(1))) },
            { repository.export(appVersion = "1.0.0", savedAtMillis = 1L) },
            { repository.exportOver(document, appVersion = "1.0.0", savedAtMillis = 1L) },
            { repository.merge(document, appVersion = "1.0.0", savedAtMillis = 1L) },
            { repository.replace(document, appVersion = "1.0.0", savedAtMillis = 1L) },
            { repository.onSynced(document) },
        )

        calls.forEach { call ->
            val thrown = runCatching { call() }.exceptionOrNull()
            assertTrue("$thrown", thrown is CancellationException)
        }
    }

    private fun throwingStore(
        error: Throwable,
    ): CloudDocumentStore = mockk {
        coEvery { export(any()) } throws error
        coEvery { exportOver(any(), any()) } throws error
        coEvery { merge(any(), any()) } throws error
        coEvery { replace(any(), any()) } throws error
        coEvery { encode(any()) } throws error
        coEvery { decode(any()) } throws error
        coEvery { onSynced(any()) } throws error
    }

    private fun createRepository(
        cloudDocumentStore: CloudDocumentStore,
        dispatcherProvider: DispatcherProvider = TestDispatcherProvider(),
    ) = CloudDocumentRepositoryImpl(
        cloudDocumentStore = cloudDocumentStore,
        // Hand-written: the answer holds a value class.
        cloudDeviceIdLocalDataSource = object : CloudDeviceIdLocalDataSource {
            override suspend fun getDeviceId(): Answer<CloudDeviceId, Failure> = deviceId
        },
        cloudPayloadLocalDataSource = CloudPayloadLocalDataSourceImpl(
            GzipCloudSaveCompressor(),
            TestDispatcherProvider(),
        ),
        dispatcherProvider = dispatcherProvider,
    )
}
