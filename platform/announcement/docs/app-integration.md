[← platform-announcement](../README.md)

# App integration

What an app adds to use announcements. Set up the dependencies and `AnnouncementDILibrary` first
([README](../README.md#set-up)).

## 1. Hand the messages to the module

platform-device has one `FCMNotificationMapper` binding, so the module cannot add its own. The app's mapper reads
the payload `type` and hands announcements to `AnnouncementMessageHandler`. The handler posts the notification itself
and returns `null`:

```kotlin
internal class AppFCMNotificationMapper(
    private val announcementMessageHandler: AnnouncementMessageHandler,
) : FCMNotificationMapper {

    override fun map(message: RemoteMessage): NotificationData? = when (typeOf(message)) {
        ANNOUNCEMENT_TYPE -> announcementMessageHandler.handle(message)
        else -> null // or the app's other message types
    }

    private fun typeOf(message: RemoteMessage): String? = message.data["payload"]
        ?.let { payload -> runCatching { JSONObject(payload).optString("type") }.getOrNull() }

    private companion object {
        const val ANNOUNCEMENT_TYPE = "announcement"
    }
}
```

Bind it in a module loaded after `DeviceDILibrary`. It replaces the platform one only because `KoinDIApp`
(platform-core) starts Koin with `allowOverride = true` and the definition loaded last wins, so the order of the
libraries and modules matters:

```kotlin
factoryOf(::AppFCMNotificationMapper) bind FCMNotificationMapper::class
```

## 2. Bind the ports

**`AnnouncementDestinationResolver` (required).** Maps `destination` + `target_id` to the tap intent. Open Home for
anything unknown: the payload is untrusted.

```kotlin
internal class AppAnnouncementDestinationResolver(
    private val context: Context,
    private val launcherActivityClass: Class<out Activity>, // your launcher activity
) : AnnouncementDestinationResolver {

    override fun contentIntent(
        destination: String,
        targetId: AnnouncementTargetId?,
        campaignId: AnnouncementId,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, launcherActivityClass)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("announcement_destination", destination)
            .putExtra("announcement_target_id", targetId?.value)
            .putExtra("announcement_campaign_id", campaignId.value)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
```

Your launcher activity reads the extras again as untrusted data (it is exported): it checks the destination against its own
list and the ids with `AnnouncementId.of` / `AnnouncementTargetId.of`.

**`AnnouncementUserToggle` (required).** The "News and updates" switch of the app's settings, on by default.

**`AnnouncementsEnabledProvider` (optional).** The remote switch. Without it, announcements are always on. Wrap
platform-featureflag's `IsFeatureFlagEnabledUseCase` with the app's flag (default `true`); it already waits at most
2 s for the first fetch.

**`AnnouncementExtraRule` (optional).** One more rule, checked last, only when the module would show the message.

```kotlin
module {
    factoryOf(::AppFCMNotificationMapper) bind FCMNotificationMapper::class
    factory<AnnouncementDestinationResolver> {
        AppAnnouncementDestinationResolver(androidContext(), launcherActivityClass = LandingActivity::class.java)
    }
    factoryOf(::AppAnnouncementUserToggle) bind AnnouncementUserToggle::class
    factoryOf(::RemoteConfigAnnouncementsEnabledProvider) bind AnnouncementsEnabledProvider::class
}
```

## 3. Join the topic

Enable the initializer inside the androidx.startup provider of the app manifest:

```xml
<provider
    android:name="androidx.startup.InitializationProvider"
    android:authorities="${applicationId}.androidx-startup"
    android:exported="false"
    tools:node="merge">
    <meta-data
        android:name="com.raxdenstudios.platform.announcement.initializer.AnnouncementTopicInitializer"
        android:value="androidx.startup" />
</provider>
```

## 4. The notification channel

The app gives the channel as plain values in `AnnouncementConfig`, because `provideLibs()` has no `Context`:

```kotlin
AnnouncementConfig(
    topic = "radio_news",
    notificationId = 7_304,
    smallIcon = R.drawable.ic_notification,
    channelId = "radio_announcements",
    channelName = R.string.announcements_channel_name, // for example "News and updates"
    channelDescription = R.string.announcements_channel_description,
    channelImportance = NotificationManager.IMPORTANCE_DEFAULT, // the default, can be left out
)
```

- The module builds the `NotificationChannel` each time it posts an announcement, reading the name and description
  from the app resources. So they follow the current app language. Add both strings in every language the app ships.
- platform-device creates the channel the first time an announcement is posted. After that Android keeps the
  importance the user chose; a new `channelImportance` has no effect on devices that already have the channel.

## 5. Debug receiver (debug builds only)

A receiver in `src/debug` runs a payload through the real pipeline as a direct message (no window, no daily limit):

```kotlin
internal class DebugAnnouncementReceiver : BroadcastReceiver(), KoinComponent {

    private val announcementMessageHandler: AnnouncementMessageHandler by inject()
    private val coroutineScopeProvider: CoroutineScopeProvider by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val payload = intent.getStringExtra("payload") ?: return
        val pendingResult = goAsync()
        coroutineScopeProvider.io.launch {
            announcementMessageHandler.handlePayload(JSONObject(payload), AnnouncementOrigin.Direct)
            pendingResult.finish()
        }
    }
}
```

```bash
adb shell am broadcast -a <app>.DEBUG_ANNOUNCEMENT -p <package> \
  --es payload '{"type":"announcement","id":"debug_sample","destination":"home","titles":{"en":"Hello"},"bodies":{"en":"A test announcement."}}'
```

## 6. Test on a real device (release builds)

A direct send needs the FCM token of the device and `"direct": true` in the payload. Debug builds log it (`FCMTokenInitializer`). For release builds, the
app can offer a hidden way to copy it, for example five taps on the version number in its settings, using
platform-device's `GetFCMTokenUseCase`. The token is personal data: copy it only on the user's own action, never send
it anywhere.

## Checklist

- [ ] `AnnouncementDILibrary(config)` loaded after Core, Device and Notification libraries.
- [ ] `FCMNotificationMapper` hands `announcement` messages to the handler.
- [ ] `AnnouncementDestinationResolver` and `AnnouncementUserToggle` bound.
- [ ] `AnnouncementTopicInitializer` in the manifest.
- [ ] Remote switch bound if the app has one.
- [ ] Sender sends broadcasts to `topic` and tests to `token` with `"direct": true`. A token send without it is a
  broadcast (proven on a device on 2026-12-24); a condition send must never carry it.
