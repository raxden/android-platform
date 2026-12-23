package com.raxdenstudios.platform.announcement.data.datasource

import com.google.firebase.messaging.FirebaseMessaging
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.data.ext.awaitUnitAnswer
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * The device's subscription to an FCM topic through [FirebaseMessaging] (the platform has no public use case to leave
 * a topic). FCM may never complete a call made offline, so each one gives up after the platform task timeout with a
 * failure and the next sync retries.
 *
 * [FirebaseMessaging] is only obtained on the first call, so building this data source never touches Firebase.
 */
internal interface AnnouncementTopicRemoteDataSource {

    suspend fun subscribe(
        topic: String,
    ): Answer<Unit, Failure>

    suspend fun unsubscribe(
        topic: String,
    ): Answer<Unit, Failure>
}

internal class AnnouncementTopicRemoteDataSourceImpl(
    firebaseMessagingProvider: () -> FirebaseMessaging,
) : AnnouncementTopicRemoteDataSource {

    private val firebaseMessaging: FirebaseMessaging by lazy(firebaseMessagingProvider)

    override suspend fun subscribe(
        topic: String,
    ): Answer<Unit, Failure> = firebaseMessaging.subscribeToTopic(topic)
        .awaitUnitAnswer("Error subscribing to topic $topic")

    override suspend fun unsubscribe(
        topic: String,
    ): Answer<Unit, Failure> = firebaseMessaging.unsubscribeFromTopic(topic)
        .awaitUnitAnswer("Error unsubscribing from topic $topic")
}
