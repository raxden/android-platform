package com.raxdenstudios.platform.announcement.data.repository

import android.app.NotificationChannel
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.announcement.AnnouncementConfig
import com.raxdenstudios.platform.announcement.data.datasource.AnnouncementTopicRemoteDataSource
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class AnnouncementTopicRepositoryImplTest {

    private val remoteDataSource: AnnouncementTopicRemoteDataSource = mockk()
    private val channel: NotificationChannel = mockk()
    private val config = AnnouncementConfig(
        topic = "news_v2",
        legacyTopics = listOf("news"),
        notificationId = 7_304,
        smallIcon = 1,
        channel = channel,
    )

    private lateinit var repository: AnnouncementTopicRepositoryImpl

    @Before
    fun setUp() {
        coEvery { remoteDataSource.subscribe(any()) } returns Answer.Success(Unit)
        coEvery { remoteDataSource.unsubscribe(any()) } returns Answer.Success(Unit)
        repository = AnnouncementTopicRepositoryImpl(remoteDataSource, config)
    }

    @Test
    fun `Given the device When subscribing Then the topic of the config is joined and the legacy one is left`() =
        runTest {
            assertEquals(Answer.Success(Unit), repository.subscribe())

            coVerify(exactly = 1) { remoteDataSource.subscribe("news_v2") }
            coVerify(exactly = 1) { remoteDataSource.unsubscribe("news") }
        }

    @Test
    fun `Given the device When unsubscribing Then the topic and the legacy one are left`() = runTest {
        assertEquals(Answer.Success(Unit), repository.unsubscribe())

        coVerify(exactly = 1) { remoteDataSource.unsubscribe("news_v2") }
        coVerify(exactly = 1) { remoteDataSource.unsubscribe("news") }
        coVerify(exactly = 0) { remoteDataSource.subscribe(any()) }
    }

    @Test
    fun `Given the data source fails When subscribing Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("fcm"))
        coEvery { remoteDataSource.subscribe(any()) } returns failure

        assertEquals(failure, repository.subscribe())
    }

    @Test
    fun `Given the data source fails When unsubscribing Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("fcm"))
        coEvery { remoteDataSource.unsubscribe(any()) } returns failure

        assertEquals(failure, repository.unsubscribe())
    }

    @Test
    fun `Given the topic cannot be joined When subscribing Then the legacy topic is not left`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("fcm"))
        coEvery { remoteDataSource.subscribe("news_v2") } returns failure

        assertEquals(failure, repository.subscribe())

        coVerify(exactly = 1) { remoteDataSource.subscribe("news_v2") }
        coVerify(exactly = 0) { remoteDataSource.unsubscribe(any()) }
    }

    @Test
    fun `Given the legacy topic cannot be left When subscribing Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("legacy"))
        coEvery { remoteDataSource.unsubscribe("news") } returns failure

        assertEquals(failure, repository.subscribe())

        coVerify(exactly = 1) { remoteDataSource.subscribe("news_v2") }
    }

    @Test
    fun `Given the topic cannot be left When unsubscribing Then the legacy topic is still tried`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("new"))
        coEvery { remoteDataSource.unsubscribe("news_v2") } returns failure

        assertEquals(failure, repository.unsubscribe())

        coVerify(exactly = 1) { remoteDataSource.unsubscribe("news") }
    }

    @Test
    fun `Given the legacy topic cannot be left When unsubscribing Then its failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("legacy"))
        coEvery { remoteDataSource.unsubscribe("news") } returns failure

        assertEquals(failure, repository.unsubscribe())

        coVerify(exactly = 1) { remoteDataSource.unsubscribe("news_v2") }
    }

    @Test
    fun `Given both topics fail When unsubscribing Then the topic failure is returned`() = runTest {
        val newFailure = Answer.Failure(Failure.Unknown("new"))
        val legacyFailure = Answer.Failure(Failure.Unknown("legacy"))
        coEvery { remoteDataSource.unsubscribe("news_v2") } returns newFailure
        coEvery { remoteDataSource.unsubscribe("news") } returns legacyFailure

        assertEquals(newFailure, repository.unsubscribe())
    }

    @Test
    fun `Given no legacy topics When subscribing Then only the topic is joined`() = runTest {
        repository = AnnouncementTopicRepositoryImpl(remoteDataSource, config.copy(legacyTopics = emptyList()))

        assertEquals(Answer.Success(Unit), repository.subscribe())

        coVerify(exactly = 1) { remoteDataSource.subscribe("news_v2") }
        coVerify(exactly = 0) { remoteDataSource.unsubscribe(any()) }
    }

    @Test
    fun `Given no legacy topics When unsubscribing Then only the topic is left`() = runTest {
        repository = AnnouncementTopicRepositoryImpl(remoteDataSource, config.copy(legacyTopics = emptyList()))

        assertEquals(Answer.Success(Unit), repository.unsubscribe())

        coVerify(exactly = 1) { remoteDataSource.unsubscribe("news_v2") }
        coVerify(exactly = 1) { remoteDataSource.unsubscribe(any()) }
    }

    @Test
    fun `Given two legacy topics When subscribing Then both are left`() = runTest {
        repository = AnnouncementTopicRepositoryImpl(
            remoteDataSource,
            config.copy(legacyTopics = listOf("news", "old_news")),
        )

        repository.subscribe()

        coVerify(exactly = 1) { remoteDataSource.unsubscribe("news") }
        coVerify(exactly = 1) { remoteDataSource.unsubscribe("old_news") }
    }
}
