package com.raxdenstudios.platform.notification.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.notification.domain.model.NotificationTopic

/**
 * Optional, bound by the app: shifts the UTC offset topic [SyncNotificationTopicUseCase] subscribes to, e.g. so each
 * user gets the push at an hour of their choice instead of the hour the server targets. While it is not bound, the
 * device subscribes to the topic of its own UTC offset.
 *
 * The server sends to the topic of offset `X` when it is its target hour `T` at `UTC+X`. A device at offset `O` that
 * wants the push at local hour `H` returns `T - H`: it then listens to `X = O + (T - H)`, brought into
 * [NotificationTopic.MIN_UTC_OFFSET_HOURS]..[NotificationTopic.MAX_UTC_OFFSET_HOURS] by adding or taking whole days.
 *
 * The shift is read on every sync, under the sync lock. When it changes (e.g. the user picks another hour), the app
 * runs `NotificationTopicSyncer.sync()` itself: the library only syncs at the app start and on time zone changes.
 */
interface NotificationTopicOffsetShift {

    /**
     * The hours to add to the device's whole-hour UTC offset; `0` keeps the device's own topic. A failure fails the
     * sync without subscribing, leaving or saving anything, and the next sync retries it. Must not throw.
     */
    suspend fun shiftHours(): Answer<Int, Failure>
}
