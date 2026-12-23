package com.raxdenstudios.platform.announcement.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.announcement.data.repository.AnnouncementTopicRepository
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Subscribes the device to the app's announcements topic (`AnnouncementConfig.topic`) while the user wants
 * announcements ([Params.isEnabled]) and leaves it otherwise: announcements turned off are not even sent to the
 * device. Either way the `AnnouncementConfig.legacyTopics` are left, after the topic is joined.
 *
 * Idempotent, so it can run on every process start (restoring a subscription FCM lost) and on every change of the
 * toggle, as `AnnouncementTopicInitializer` does. It does not look at the notification permission. Fails when FCM
 * does not answer; the next run retries.
 */
interface SyncAnnouncementTopicUseCase : SuspendUseCase<SyncAnnouncementTopicUseCase.Params, Unit> {

    /** @property isEnabled Whether the user keeps announcements on: subscribe when `true`, leave when `false`. */
    data class Params(
        val isEnabled: Boolean,
    )
}

internal class SyncAnnouncementTopicUseCaseImpl(
    private val repository: AnnouncementTopicRepository,
) : SyncAnnouncementTopicUseCase {

    override suspend fun invoke(
        params: SyncAnnouncementTopicUseCase.Params,
    ): Answer<Unit, Failure> = if (params.isEnabled) repository.subscribe() else repository.unsubscribe()
}
