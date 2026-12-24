package com.raxdenstudios.platform.announcement.service

import android.app.NotificationChannel
import android.app.PendingIntent
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.RemoteMessage
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.announcement.AnnouncementConfig
import com.raxdenstudios.platform.announcement.domain.DecideAnnouncementUseCase
import com.raxdenstudios.platform.announcement.domain.MarkAnnouncementShownUseCase
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementDecision
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementMessageFixture
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementOrigin
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementSkipReason
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementTargetId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementText
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.domain.usecase.SendNotificationUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.time.Duration.Companion.milliseconds

internal class AnnouncementMessageHandlerImplTest {

    private val parser: AnnouncementPayloadParser = mockk()
    private val decideAnnouncementUseCase: DecideAnnouncementUseCase = mockk()
    private val markAnnouncementShownUseCase: MarkAnnouncementShownUseCase = mockk()
    private val sendNotificationUseCase: SendNotificationUseCase = mockk()
    private val destinationResolver: AnnouncementDestinationResolver = mockk()
    private val deviceLanguageProvider: DeviceLanguageProvider = mockk()
    private val appVersionCodeProvider: AppVersionCodeProvider = mockk()
    private val tracker: AnnouncementTracker = mockk(relaxed = true)
    private val channel: NotificationChannel = mockk()
    private val channelFactory: AnnouncementChannelFactory = mockk()
    private val pendingIntent: PendingIntent = mockk()
    private val remoteMessage: RemoteMessage = mockk()

    private val config = AnnouncementConfig(
        topic = "news",
        notificationId = 7_304,
        smallIcon = 99,
        channelId = "announcements",
        channelName = 1,
        channelDescription = 2,
    )
    private val zone = ZoneId.of("Europe/Madrid")
    private val now = LocalDateTime.of(2027, 1, 15, 12, 30)
    private val clock = Clock.fixed(now.atZone(zone).toInstant(), zone)
    private val message = AnnouncementMessageFixture.mock
    private val text = AnnouncementText("Hay un mundo nuevo", "Te esperan veinte niveles nuevos.")
    private val payload = """{"type":"announcement","id":"new_world_2027_01"}"""

    private lateinit var handler: AnnouncementMessageHandlerImpl

    @Before
    fun setUp() {
        every { remoteMessage.data } returns mapOf("payload" to payload)
        every { remoteMessage.from } returns "/topics/news"
        every { parser.parse(any()) } returns message
        coEvery { decideAnnouncementUseCase(any()) } returns Answer.Success(AnnouncementDecision.Show(text))
        coEvery { sendNotificationUseCase(any()) } returns Answer.Success(Unit)
        coEvery { markAnnouncementShownUseCase(any()) } returns Answer.Success(Unit)
        every { deviceLanguageProvider.languageTags() } returns listOf("es-ES", "en-GB")
        every { appVersionCodeProvider.versionCode() } returns 1L
        every { destinationResolver.contentIntent(any(), any(), any(), any()) } returns pendingIntent
        every { channelFactory.create() } returns channel
        handler = createHandler()
    }

    private fun createHandler(
        dispatcher: TestDispatcherProvider = TestDispatcherProvider(),
        readTimeout: kotlin.time.Duration = AnnouncementMessageHandlerImpl.READ_TIMEOUT,
    ) = AnnouncementMessageHandlerImpl(
        dispatcherProvider = dispatcher,
        parser = parser,
        decideAnnouncementUseCase = decideAnnouncementUseCase,
        markAnnouncementShownUseCase = markAnnouncementShownUseCase,
        sendNotificationUseCase = sendNotificationUseCase,
        destinationResolver = destinationResolver,
        channelFactory = channelFactory,
        deviceLanguageProvider = deviceLanguageProvider,
        appVersionCodeProvider = appVersionCodeProvider,
        tracker = tracker,
        config = config,
        clockProvider = { clock },
        readTimeout = readTimeout,
    )

    private fun decideParams(
        origin: AnnouncementOrigin = AnnouncementOrigin.Broadcast,
        appVersionCode: Long? = 1L,
    ) = DecideAnnouncementUseCase.Params(
        message = message,
        origin = origin,
        languageTags = listOf("es-ES", "en-GB"),
        appVersionCode = appVersionCode,
        now = now,
    )

    @Test
    fun `Given an announcement is due When handled Then it returns null`() {
        assertNull(handler.handle(remoteMessage))
    }

    @Test
    fun `Given an announcement is due When handled Then it is received, posted, marked and shown in order`() {
        handler.handle(remoteMessage)

        verify(exactly = 1) { tracker.received(message.id) }
        coVerify(exactly = 1) { sendNotificationUseCase(any()) }
        coVerify(exactly = 1) {
            markAnnouncementShownUseCase(
                MarkAnnouncementShownUseCase.Params(
                    message.id,
                    LocalDate.of(2027, 1, 15),
                    AnnouncementOrigin.Broadcast,
                ),
            )
        }
        verify(exactly = 1) { tracker.shown(message.id) }
        verify(exactly = 0) { tracker.skipped(any(), any()) }
    }

    @Test
    fun `Given the payload When handled Then the parser receives the JSON of data payload`() {
        val json = slot<JSONObject>()
        every { parser.parse(capture(json)) } returns message

        handler.handle(remoteMessage)

        assertEquals("new_world_2027_01", json.captured.getString("id"))
    }

    @Test
    fun `Given the device language and version When handled Then they are forwarded to the decision with the time`() {
        handler.handle(remoteMessage)

        coVerify(exactly = 1) { decideAnnouncementUseCase(decideParams()) }
    }

    @Test
    fun `Given the app version cannot be read When handled Then the decision gets a null version code`() {
        every { appVersionCodeProvider.versionCode() } returns null

        handler.handle(remoteMessage)

        coVerify(exactly = 1) { decideAnnouncementUseCase(decideParams(appVersionCode = null)) }
    }

    @Test
    fun `Given the config and the text When posting Then the notification data is built from them`() {
        val params = slot<SendNotificationUseCase.Params>()
        coEvery { sendNotificationUseCase(capture(params)) } returns Answer.Success(Unit)
        val targeted = message.copy(destination = "campaign", targetId = AnnouncementTargetId("level_12"))
        every { parser.parse(any()) } returns targeted

        handler.handle(remoteMessage)

        val data = params.captured.notificationData
        assertEquals(7_304, data.id)
        assertEquals(99, data.smallIcon)
        assertEquals("Hay un mundo nuevo", data.contentTitle)
        assertEquals("Te esperan veinte niveles nuevos.", data.contentText)
        assertEquals("Te esperan veinte niveles nuevos.", data.bigText)
        assertEquals(NotificationCompat.PRIORITY_DEFAULT, data.priority)
        assertTrue(data.autoCancel)
        assertSame(channel, data.channel)
        assertSame(pendingIntent, data.contentIntent)
        verify(exactly = 1) {
            destinationResolver.contentIntent(
                destination = "campaign",
                targetId = AnnouncementTargetId("level_12"),
                campaignId = targeted.id,
                requestCode = 7_304,
            )
        }
    }

    @Test
    fun `Given a message from the topic When handled Then the origin is Broadcast`() {
        handler.handle(remoteMessage)

        coVerify(exactly = 1) { decideAnnouncementUseCase(decideParams(origin = AnnouncementOrigin.Broadcast)) }
    }

    @Test
    fun `Given a token message without direct When handled Then the origin is Broadcast`() {
        every { remoteMessage.from } returns "123456789"

        handler.handle(remoteMessage)

        coVerify(exactly = 1) { decideAnnouncementUseCase(decideParams(origin = AnnouncementOrigin.Broadcast)) }
    }

    @Test
    fun `Given a token message with direct When handled Then the origin is Direct and it is marked as direct`() {
        val directMessage = message.copy(isDirectRequested = true)
        every { remoteMessage.from } returns "123456789"
        every { parser.parse(any()) } returns directMessage

        handler.handle(remoteMessage)

        coVerify(exactly = 1) {
            decideAnnouncementUseCase(decideParams(origin = AnnouncementOrigin.Direct).copy(message = directMessage))
        }
        coVerify(exactly = 1) {
            markAnnouncementShownUseCase(
                MarkAnnouncementShownUseCase.Params(message.id, LocalDate.of(2027, 1, 15), AnnouncementOrigin.Direct),
            )
        }
    }

    @Test
    fun `Given a message with no sender When handled Then the origin is Broadcast`() {
        every { remoteMessage.from } returns null

        handler.handle(remoteMessage)

        coVerify(exactly = 1) { decideAnnouncementUseCase(decideParams(origin = AnnouncementOrigin.Broadcast)) }
    }

    @Test
    fun `Given a topic message that asks to be direct When handled Then the origin is Broadcast`() {
        every { parser.parse(any()) } returns message.copy(isDirectRequested = true)

        handler.handle(remoteMessage)

        coVerify(exactly = 1) {
            decideAnnouncementUseCase(
                decideParams(origin = AnnouncementOrigin.Broadcast)
                    .copy(message = message.copy(isDirectRequested = true)),
            )
        }
    }

    @Test
    fun `Given a payload and an origin When handled as payload Then the given origin is used`() {
        every { remoteMessage.from } returns "/topics/news"

        handler.handlePayload(JSONObject(payload), AnnouncementOrigin.Direct)

        coVerify(exactly = 1) { decideAnnouncementUseCase(decideParams(origin = AnnouncementOrigin.Direct)) }
        verify(exactly = 1) { tracker.shown(message.id) }
    }

    @Test
    fun `Given the payload is invalid When handled Then it is received with no id and skipped as InvalidPayload`() {
        every { parser.parse(any()) } returns null

        val result = handler.handle(remoteMessage)

        assertNull(result)
        verify(exactly = 1) { tracker.received(null) }
        verify(exactly = 1) { tracker.skipped(null, AnnouncementSkipReason.InvalidPayload) }
        coVerify(exactly = 0) { decideAnnouncementUseCase(any()) }
        coVerify(exactly = 0) { sendNotificationUseCase(any()) }
    }

    @Test
    fun `Given the message has no payload When handled Then nothing is parsed, tracked or posted`() {
        every { remoteMessage.data } returns emptyMap()

        val result = handler.handle(remoteMessage)

        assertNull(result)
        verify(exactly = 0) { parser.parse(any()) }
        verify(exactly = 0) { tracker.received(any()) }
        verify(exactly = 0) { tracker.skipped(any(), any()) }
        coVerify(exactly = 0) { decideAnnouncementUseCase(any()) }
    }

    @Test
    fun `Given the payload is not JSON When handled Then nothing is parsed, tracked or posted`() {
        every { remoteMessage.data } returns mapOf("payload" to "this is not json")

        val result = handler.handle(remoteMessage)

        assertNull(result)
        verify(exactly = 0) { parser.parse(any()) }
        verify(exactly = 0) { tracker.received(any()) }
        verify(exactly = 0) { tracker.skipped(any(), any()) }
        coVerify(exactly = 0) { sendNotificationUseCase(any()) }
    }

    @Test
    fun `Given the decision skips When handled Then its reason is tracked and nothing is posted or marked`() {
        coEvery { decideAnnouncementUseCase(any()) } returns
            Answer.Success(AnnouncementDecision.Skip(AnnouncementSkipReason.DeferredToReminder))

        val result = handler.handle(remoteMessage)

        assertNull(result)
        verify(exactly = 1) { tracker.skipped(message.id, AnnouncementSkipReason.DeferredToReminder) }
        verify(exactly = 0) { tracker.shown(any()) }
        coVerify(exactly = 0) { sendNotificationUseCase(any()) }
        coVerify(exactly = 0) { markAnnouncementShownUseCase(any()) }
    }

    @Test
    fun `Given the decision fails When handled Then it is skipped as Unavailable`() {
        coEvery { decideAnnouncementUseCase(any()) } returns Answer.Failure(Failure.Unknown("db"))

        handler.handle(remoteMessage)

        verify(exactly = 1) { tracker.skipped(message.id, AnnouncementSkipReason.Unavailable) }
        coVerify(exactly = 0) { sendNotificationUseCase(any()) }
        coVerify(exactly = 0) { markAnnouncementShownUseCase(any()) }
    }

    @Test
    fun `Given the decision takes longer than the read timeout When handled Then it is skipped as Unavailable`() {
        coEvery { decideAnnouncementUseCase(any()) } coAnswers { awaitCancellation() }
        val slowHandler = createHandler(
            dispatcher = TestDispatcherProvider(Dispatchers.Default),
            readTimeout = 50.milliseconds,
        )

        val result = slowHandler.handle(remoteMessage)

        assertNull(result)
        verify(exactly = 1) { tracker.skipped(message.id, AnnouncementSkipReason.Unavailable) }
        coVerify(exactly = 0) { sendNotificationUseCase(any()) }
        coVerify(exactly = 0) { markAnnouncementShownUseCase(any()) }
    }

    @Test
    fun `Given posting is unauthorized When handled Then it is not marked and PermissionDenied is tracked`() {
        coEvery { sendNotificationUseCase(any()) } returns Answer.Failure(Failure.Unauthorized("revoked"))

        val result = handler.handle(remoteMessage)

        assertNull(result)
        coVerify(exactly = 0) { markAnnouncementShownUseCase(any()) }
        verify(exactly = 1) { tracker.skipped(message.id, AnnouncementSkipReason.PermissionDenied) }
        verify(exactly = 0) { tracker.shown(any()) }
    }

    @Test
    fun `Given posting fails for another reason When handled Then it is not marked and Unavailable is tracked`() {
        coEvery { sendNotificationUseCase(any()) } returns Answer.Failure(Failure.Unknown("system"))

        handler.handle(remoteMessage)

        coVerify(exactly = 0) { markAnnouncementShownUseCase(any()) }
        verify(exactly = 1) { tracker.skipped(message.id, AnnouncementSkipReason.Unavailable) }
        verify(exactly = 0) { tracker.shown(any()) }
    }

    @Test
    fun `Given marking the announcement fails When handled Then it is still tracked as shown`() {
        coEvery { markAnnouncementShownUseCase(any()) } returns Answer.Failure(Failure.Unknown("prefs"))

        val result = handler.handle(remoteMessage)

        assertNull(result)
        verify(exactly = 1) { tracker.shown(message.id) }
        verify(exactly = 0) { tracker.skipped(any(), any()) }
    }

    @Test
    fun `Given the clock When handled Then the day marked is the local day of the clock`() {
        val lateClock = Clock.fixed(Instant.parse("2027-01-15T23:30:00Z"), ZoneId.of("UTC"))
        val lateHandler = AnnouncementMessageHandlerImpl(
            dispatcherProvider = TestDispatcherProvider(),
            parser = parser,
            decideAnnouncementUseCase = decideAnnouncementUseCase,
            markAnnouncementShownUseCase = markAnnouncementShownUseCase,
            sendNotificationUseCase = sendNotificationUseCase,
            destinationResolver = destinationResolver,
            channelFactory = channelFactory,
            deviceLanguageProvider = deviceLanguageProvider,
            appVersionCodeProvider = appVersionCodeProvider,
            tracker = tracker,
            config = config,
            clockProvider = { lateClock },
        )

        lateHandler.handle(remoteMessage)

        coVerify(exactly = 1) {
            markAnnouncementShownUseCase(
                MarkAnnouncementShownUseCase.Params(
                    message.id,
                    LocalDate.of(2027, 1, 15),
                    AnnouncementOrigin.Broadcast,
                ),
            )
        }
    }

    @Test
    fun `Given the user toggle throws When handled Then unavailable is tracked and nothing is posted`() {
        coEvery { decideAnnouncementUseCase(any()) } throws IllegalStateException("toggle")

        val result = handler.handle(remoteMessage)

        assertNull(result)
        verify(exactly = 1) { tracker.skipped(message.id, AnnouncementSkipReason.Unavailable) }
        coVerify(exactly = 0) { sendNotificationUseCase(any()) }
        coVerify(exactly = 0) { markAnnouncementShownUseCase(any()) }
    }

    @Test
    fun `Given the destination resolver throws When handled Then unavailable is tracked and it returns null`() {
        every { destinationResolver.contentIntent(any(), any(), any(), any()) } throws IllegalStateException("intent")

        val result = handler.handle(remoteMessage)

        assertNull(result)
        verify(exactly = 1) { tracker.skipped(message.id, AnnouncementSkipReason.Unavailable) }
        coVerify(exactly = 0) { sendNotificationUseCase(any()) }
        coVerify(exactly = 0) { markAnnouncementShownUseCase(any()) }
        verify(exactly = 0) { tracker.shown(any()) }
    }

    @Test
    fun `Given the extra rule throws When handled Then unavailable is tracked`() {
        coEvery { decideAnnouncementUseCase(any()) } throws IllegalArgumentException("extra rule")

        handler.handle(remoteMessage)

        verify(exactly = 1) { tracker.skipped(message.id, AnnouncementSkipReason.Unavailable) }
        coVerify(exactly = 0) { sendNotificationUseCase(any()) }
    }

    @Test
    fun `Given a port throws CancellationException When handled Then it is rethrown`() {
        coEvery { decideAnnouncementUseCase(any()) } throws CancellationException("cancelled")

        val thrown = try {
            handler.handle(remoteMessage)
            null
        } catch (error: CancellationException) {
            error
        }

        assertNotNull(thrown)
        verify(exactly = 0) { tracker.skipped(any(), any()) }
        coVerify(exactly = 0) { sendNotificationUseCase(any()) }
    }
}
