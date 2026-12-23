package com.raxdenstudios.platform.announcement.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.announcement.AnnouncementConfig
import com.raxdenstudios.platform.announcement.data.datasource.AnnouncementTopicRemoteDataSource
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * The device's subscription to [AnnouncementConfig.topic], the FCM topic the app's broadcasts are sent to, and the
 * move away from the [AnnouncementConfig.legacyTopics] older app versions used.
 *
 * None of them is one of platform-notification's UTC offset topics, so the platform topic sync never leaves them.
 */
internal interface AnnouncementTopicRepository {

    /**
     * Joins the topic, then leaves every legacy topic. The legacy topics are only left once the topic is joined, so a
     * failure never leaves the device without announcements. Fails when any call fails.
     */
    suspend fun subscribe(): Answer<Unit, Failure>

    /** Leaves the topic and every legacy topic; all are tried even when one fails. Fails when any call fails. */
    suspend fun unsubscribe(): Answer<Unit, Failure>
}

internal class AnnouncementTopicRepositoryImpl(
    private val remoteDataSource: AnnouncementTopicRemoteDataSource,
    private val config: AnnouncementConfig,
) : AnnouncementTopicRepository {

    override suspend fun subscribe(): Answer<Unit, Failure> = remoteDataSource.subscribe(config.topic)
        .coFlatMap { leave(config.legacyTopics) }

    override suspend fun unsubscribe(): Answer<Unit, Failure> = leave(listOf(config.topic) + config.legacyTopics)

    /** Leaves every topic of [topics], one after another; the first failure, if any, is returned. */
    private suspend fun leave(
        topics: List<String>,
    ): Answer<Unit, Failure> {
        val answers = topics.map { topic -> remoteDataSource.unsubscribe(topic) }
        return answers.firstOrNull { answer -> answer is Answer.Failure } ?: Answer.Success(Unit)
    }
}
