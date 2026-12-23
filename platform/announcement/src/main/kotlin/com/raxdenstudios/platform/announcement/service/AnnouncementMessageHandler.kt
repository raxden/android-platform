package com.raxdenstudios.platform.announcement.service

import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.RemoteMessage
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.platform.announcement.AnnouncementConfig
import com.raxdenstudios.platform.announcement.domain.DecideAnnouncementUseCase
import com.raxdenstudios.platform.announcement.domain.MarkAnnouncementShownUseCase
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementDecision
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementMessage
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementOrigin
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementSkipReason
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementText
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.domain.model.NotificationData
import com.raxdenstudios.platform.device.domain.usecase.SendNotificationUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONException
import org.json.JSONObject
import timber.log.Timber
import java.time.Clock
import java.time.LocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Entry point of an announcement message: parses its payload, decides whether to show it, posts it and tracks what
 * happened. It posts the notification itself through platform-device's `SendNotificationUseCase`, so [handle] always
 * returns `null` to the platform `FCMMessagingService`.
 *
 * The order is: valid payload (`invalid_payload`), notification permission, remote switch, user toggle, audience,
 * text, then for a broadcast only the 09:00–20:59 window, one broadcast a day and the id dedup, then the app's
 * `AnnouncementExtraRule`. The reads are bounded to 10 s (`unavailable` when they take longer or fail). Code bound by
 * the app that throws never crashes the process: the message is skipped as `unavailable`. An announcement is
 * recorded as shown only after it was posted: a failed post is tracked as `permission_denied` (permission revoked) or
 * `unavailable`.
 *
 * Both functions block the calling thread (the FCM worker thread) until the message is handled; never call them on
 * the main thread.
 *
 * ## Usage
 *
 * The app's `FCMNotificationMapper` hands every `type: "announcement"` message to [handle]:
 *
 * ```kotlin
 * override fun map(message: RemoteMessage): NotificationData? =
 *     if (typeOf(message) == "announcement") announcementMessageHandler.handle(message) else mapOther(message)
 * ```
 */
interface AnnouncementMessageHandler {

    /**
     * Handles the announcement in `message.data["payload"]`; its origin comes from `message.from` and the payload
     * ([AnnouncementOrigin.of]). Pass only messages whose payload `type` is `announcement`. A missing payload or one
     * that is not JSON is logged and ignored. Always returns `null`: a notification due is already posted.
     */
    fun handle(
        message: RemoteMessage,
    ): NotificationData?

    /**
     * Handles the announcement payload [json] as if it arrived as [origin]. For the apps' debug receivers, which pass
     * [AnnouncementOrigin.Direct] so the hour and what was shown before do not matter.
     */
    fun handlePayload(
        json: JSONObject,
        origin: AnnouncementOrigin,
    )
}

internal class AnnouncementMessageHandlerImpl(
    private val dispatcherProvider: DispatcherProvider,
    private val parser: AnnouncementPayloadParser,
    private val decideAnnouncementUseCase: DecideAnnouncementUseCase,
    private val markAnnouncementShownUseCase: MarkAnnouncementShownUseCase,
    private val sendNotificationUseCase: SendNotificationUseCase,
    private val destinationResolver: AnnouncementDestinationResolver,
    private val channelFactory: AnnouncementChannelFactory,
    private val deviceLanguageProvider: DeviceLanguageProvider,
    private val appVersionCodeProvider: AppVersionCodeProvider,
    private val tracker: AnnouncementTracker,
    private val config: AnnouncementConfig,
    private val clockProvider: () -> Clock = Clock::systemDefaultZone,
    private val readTimeout: Duration = READ_TIMEOUT,
) : AnnouncementMessageHandler {

    override fun handle(
        message: RemoteMessage,
    ): NotificationData? {
        payloadOf(message)?.let { json ->
            process(json) { announcement -> AnnouncementOrigin.of(message.from, announcement) }
        }
        return null
    }

    override fun handlePayload(
        json: JSONObject,
        origin: AnnouncementOrigin,
    ) {
        process(json) { origin }
    }

    private fun payloadOf(
        message: RemoteMessage,
    ): JSONObject? = try {
        message.data[PAYLOAD_KEY]?.let(::JSONObject)
    } catch (error: JSONException) {
        Timber.w(error, "Unable to read the announcement payload")
        null
    }

    private fun process(
        json: JSONObject,
        originOf: (AnnouncementMessage) -> AnnouncementOrigin,
    ) = runBlocking(dispatcherProvider.io) {
        val message = parser.parse(json)
        tracker.received(message?.id)
        if (message == null) {
            tracker.skipped(campaignId = null, reason = AnnouncementSkipReason.InvalidPayload)
        } else {
            safelyDecideAndPost(message, originOf)
        }
    }

    /**
     * Runs the decision and the post, which call code the app binds (switches, extra rule, destination resolver).
     * Anything it throws would cross `runBlocking` and crash the process on the FCM thread, so it is logged and the
     * message is skipped as [AnnouncementSkipReason.Unavailable]. Cancellation is never swallowed.
     */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun safelyDecideAndPost(
        message: AnnouncementMessage,
        originOf: (AnnouncementMessage) -> AnnouncementOrigin,
    ) {
        try {
            decideAndPost(message, originOf(message))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.w(error, "Unable to handle the announcement ${message.id.value}")
            tracker.skipped(message.id, AnnouncementSkipReason.Unavailable)
        }
    }

    private suspend fun decideAndPost(
        message: AnnouncementMessage,
        origin: AnnouncementOrigin,
    ) {
        val now = LocalDateTime.now(clockProvider())
        when (val answer = withTimeoutOrNull(readTimeout) { decide(message, origin, now) }) {
            null -> onReadFailed(message.id, "timed out after $readTimeout")
            is Answer.Failure -> onReadFailed(message.id, answer.value.message)
            is Answer.Success -> onDecided(message, origin, now, answer.value)
        }
    }

    // Only the reads are bounded: once the decision is to show, the post and the record always run.
    private suspend fun decide(
        message: AnnouncementMessage,
        origin: AnnouncementOrigin,
        now: LocalDateTime,
    ): Answer<AnnouncementDecision, Failure> = decideAnnouncementUseCase(
        DecideAnnouncementUseCase.Params(
            message = message,
            origin = origin,
            languageTags = deviceLanguageProvider.languageTags(),
            appVersionCode = appVersionCodeProvider.versionCode(),
            now = now,
        ),
    )

    private suspend fun onDecided(
        message: AnnouncementMessage,
        origin: AnnouncementOrigin,
        now: LocalDateTime,
        decision: AnnouncementDecision,
    ) {
        when (decision) {
            is AnnouncementDecision.Show -> post(message, origin, now, decision.text)
            is AnnouncementDecision.Skip -> tracker.skipped(message.id, decision.reason)
        }
    }

    private suspend fun post(
        message: AnnouncementMessage,
        origin: AnnouncementOrigin,
        now: LocalDateTime,
        text: AnnouncementText,
    ) {
        val params = SendNotificationUseCase.Params(buildNotificationData(message, text))
        when (val answer = sendNotificationUseCase(params)) {
            is Answer.Success -> onPosted(message.id, origin, now)
            is Answer.Failure -> onPostFailed(message.id, answer.value)
        }
    }

    private suspend fun onPosted(
        campaignId: AnnouncementId,
        origin: AnnouncementOrigin,
        now: LocalDateTime,
    ) {
        val params = MarkAnnouncementShownUseCase.Params(campaignId, now.toLocalDate(), origin)
        val answer = markAnnouncementShownUseCase(params)
        if (answer is Answer.Failure) {
            Timber.w("Unable to record the announcement ${campaignId.value} shown: ${answer.value.message}")
        }
        tracker.shown(campaignId)
    }

    private fun onPostFailed(
        campaignId: AnnouncementId,
        failure: Failure,
    ) {
        Timber.w("Unable to post the announcement ${campaignId.value}: ${failure.message}")
        val reason = if (failure is Failure.Unauthorized) {
            AnnouncementSkipReason.PermissionDenied
        } else {
            AnnouncementSkipReason.Unavailable
        }
        tracker.skipped(campaignId, reason)
    }

    private fun onReadFailed(
        campaignId: AnnouncementId,
        cause: String?,
    ) {
        Timber.w("Unable to decide the announcement ${campaignId.value}: $cause")
        tracker.skipped(campaignId, AnnouncementSkipReason.Unavailable)
    }

    private fun buildNotificationData(
        message: AnnouncementMessage,
        text: AnnouncementText,
    ): NotificationData = NotificationData(
        id = config.notificationId,
        smallIcon = config.smallIcon,
        contentTitle = text.title,
        contentText = text.body,
        bigText = text.body,
        priority = NotificationCompat.PRIORITY_DEFAULT,
        autoCancel = true,
        channel = channelFactory.create(),
        contentIntent = destinationResolver.contentIntent(
            destination = message.destination,
            targetId = message.targetId,
            campaignId = message.id,
            requestCode = config.notificationId,
        ),
    )

    internal companion object {
        const val PAYLOAD_KEY = "payload"
        val READ_TIMEOUT = 10.seconds
    }
}
