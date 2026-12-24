# platform-announcement

This module shows free-text push announcements: news sent by hand, such as a new feature, an event or a
recommended update. A message goes to everyone (a topic) or to one device (for tests). The module checks it,
decides whether to show it, posts the notification and tracks what happened.
Back to the [root README](../../README.md).

It is meant for every app with push messages: RadioSquare and EuriborToday first, SquareBits later.

- At most **one broadcast a day**, only from **09:00 to 20:59** local time, and never the same `id` twice.
- A message sent to **one device** with `"direct": true` in the payload (a test) skips the hour, the daily limit and
  the id checks. It still needs the notification permission, both switches, a matching audience and a text. Without
  `"direct": true`, a token send is a broadcast (proven on a device on 2026-12-24: FCM cannot tell a token send from
  a condition send). Senders must set `"direct": true` on every single-device send.
- The user switch, a remote switch, the audience (language, app version) and the text apply to every message.
- The same analytics events as SquareBits: `notification_message_received`, `notification_shown`,
  `notification_skipped`.

More detail:

- [Payload](docs/payload.md): the format of the message.
- [How it works](docs/how-it-works.md): the flow, the rules, the storage and how a direct message is detected.
- [App integration](docs/app-integration.md): everything an app adds, step by step.

## Set up

The app needs Firebase (`google-services.json` and the Google Services plugin) and platform-device's
`FCMMessagingService`, which receives the messages.

**1. Add the dependencies.**

```kotlin
implementation(platform(libs.platform.bom))
implementation(libs.platform.announcement) // com.raxdenstudios:platform-announcement
implementation(libs.platform.core) // com.raxdenstudios:platform-core
implementation(platform(libs.commons.bom))
implementation(libs.commons.core) // com.raxdenstudios:commons-core
```

**2. Load the library** after `CoreDILibrary`, `DeviceDILibrary` and `NotificationDILibrary`:

```kotlin
override fun provideLibs(): List<DILibrary> = listOf(
    CoreDILibrary(),
    DeviceDILibrary(),
    NotificationDILibrary(),
    AnnouncementDILibrary(
        config = AnnouncementConfig(
            topic = "radio_news",
            notificationId = 7_304,
            smallIcon = R.drawable.ic_notification,
            channelId = "radio_announcements",
            channelName = R.string.announcements_channel_name,
            channelDescription = R.string.announcements_channel_description,
        ),
    ),
    // ...
)
```

**3. Bind the app's pieces**: `AnnouncementDestinationResolver` and `AnnouncementUserToggle` (required),
`AnnouncementsEnabledProvider` and `AnnouncementExtraRule` (optional).

**4. Hand the messages over** from the app's `FCMNotificationMapper` to `AnnouncementMessageHandler.handle`.

**5. Enable `AnnouncementTopicInitializer`** in the app manifest, so the device joins the topic.

Steps 3 to 5 with code: [App integration](docs/app-integration.md).

## Public API

| Type | Use |
|---|---|
| `AnnouncementDILibrary(config)` | Loads the module |
| `AnnouncementConfig` | Topic, legacy topics, notification id, small icon and channel (id, name and description string resources, importance) of the app |
| `AnnouncementMessageHandler` | `handle(RemoteMessage)` for the FCM mapper; `handlePayload(json, origin)` for debug receivers |
| `AnnouncementPayloadParser` | Reads and checks a payload (`parse(JSONObject)`) |
| `AnnouncementDestinationResolver` | App port: `destination` + `target_id` → the tap `PendingIntent` |
| `AnnouncementUserToggle` | App port: the user's "News and updates" switch (`isEnabled()`, `observe()`) |
| `AnnouncementsEnabledProvider` | Optional app port: the remote switch (on when not bound) |
| `AnnouncementExtraRule` | Optional app port: one more rule, checked last |
| `SyncAnnouncementTopicUseCase` | Joins or leaves the topic |
| `AnnouncementTopicInitializer` | Keeps the topic in line with the user switch, from app start |
| `AnnouncementMessage`, `AnnouncementId`, `AnnouncementTargetId`, `AnnouncementAudience` | The message as parsed |
| `AnnouncementOrigin` | `Broadcast` or `Direct` |
| `AnnouncementSkipReason` | Why a message showed nothing (analytics `reason`) |
