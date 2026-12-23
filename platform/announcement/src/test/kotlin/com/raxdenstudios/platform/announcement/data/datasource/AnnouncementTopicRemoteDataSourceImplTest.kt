package com.raxdenstudios.platform.announcement.data.datasource

import com.google.android.gms.tasks.OnCompleteListener
import com.google.android.gms.tasks.Task
import com.google.firebase.messaging.FirebaseMessaging
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

internal class AnnouncementTopicRemoteDataSourceImplTest {

    private val firebaseMessaging: FirebaseMessaging = mockk()
    private val task: Task<Void> = mockk()

    private var providerCalls = 0

    private lateinit var dataSource: AnnouncementTopicRemoteDataSourceImpl

    @Before
    fun setUp() {
        every { task.addOnCompleteListener(any<OnCompleteListener<Void>>()) } answers {
            firstArg<OnCompleteListener<Void>>().onComplete(task)
            task
        }
        every { task.isSuccessful } returns true
        every { task.isCanceled } returns false
        every { task.result } returns null
        every { firebaseMessaging.subscribeToTopic(any()) } returns task
        every { firebaseMessaging.unsubscribeFromTopic(any()) } returns task
        dataSource = AnnouncementTopicRemoteDataSourceImpl(
            firebaseMessagingProvider = {
                providerCalls++
                firebaseMessaging
            },
        )
    }

    private fun failTask(
        exception: Exception?,
        isCanceled: Boolean = false,
    ) {
        every { task.isSuccessful } returns false
        every { task.isCanceled } returns isCanceled
        every { task.exception } returns exception
    }

    @Test
    fun `Given the data source is built When nothing is called Then Firebase is not touched`() {
        assertEquals(0, providerCalls)
    }

    @Test
    fun `Given FCM accepts When subscribing Then it subscribes to the topic and succeeds`() = runTest {
        val result = dataSource.subscribe("news")

        assertEquals(Answer.Success(Unit), result)
        verify(exactly = 1) { firebaseMessaging.subscribeToTopic("news") }
        verify(exactly = 0) { firebaseMessaging.unsubscribeFromTopic(any()) }
    }

    @Test
    fun `Given FCM accepts When unsubscribing Then it leaves the topic and succeeds`() = runTest {
        val result = dataSource.unsubscribe("news")

        assertEquals(Answer.Success(Unit), result)
        verify(exactly = 1) { firebaseMessaging.unsubscribeFromTopic("news") }
        verify(exactly = 0) { firebaseMessaging.subscribeToTopic(any()) }
    }

    @Test
    fun `Given several calls When used Then FirebaseMessaging is obtained once`() = runTest {
        dataSource.subscribe("a")
        dataSource.unsubscribe("a")
        dataSource.subscribe("b")

        assertEquals(1, providerCalls)
    }

    @Test
    fun `Given FCM fails When subscribing Then it fails with Unknown mentioning the topic`() = runTest {
        failTask(IllegalStateException("offline"))

        val result = dataSource.subscribe("news")

        val failure = (result as Answer.Failure).value
        assertTrue(failure is Failure.Unknown)
        assertTrue(failure.message.contains("Error subscribing to topic news"))
    }

    @Test
    fun `Given FCM fails When unsubscribing Then it fails with Unknown mentioning the topic`() = runTest {
        failTask(IllegalStateException("offline"))

        val result = dataSource.unsubscribe("news")

        val failure = (result as Answer.Failure).value
        assertTrue(failure is Failure.Unknown)
        assertTrue(failure.message.contains("Error unsubscribing from topic news"))
    }

    @Test
    fun `Given the task is cancelled When subscribing Then it fails with Unknown`() = runTest {
        failTask(exception = null, isCanceled = true)

        val result = dataSource.subscribe("news")

        assertTrue((result as Answer.Failure).value is Failure.Unknown)
    }
}
