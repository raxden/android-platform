# platform-notification

This module gives two things to every app with push notifications: the notification permission and FCM topics per UTC offset.
Back to the [root README](../../README.md).

- Permission: reads the notification permission (`POST_NOTIFICATIONS` on Android 13+) as one state, and shows the system dialog when it can still be shown.
- Topics: keeps the device subscribed to the FCM topic of its UTC offset (`<prefix>p1`, `<prefix>m5`, `<prefix>0`). So the server can send a push at the same local hour everywhere. The topic is synced at app start and when the time zone changes.

```kotlin
getNotificationPermissionStateUseCase(GetNotificationPermissionStateUseCase.Params) // Granted, Requestable, Blocked or Disabled
notificationTopicSyncer.sync() // subscribes to a topic like "radio_daily_utc_p1"
```

More detail:

- [Permission](docs/permission.md): states, use cases and the launcher.
- [Topics](docs/topics.md): how the sync works, the time zone receiver and the per-user hour.

## Set up

The app needs Firebase (`google-services.json` and the Google Services plugin).
The module manifest declares `POST_NOTIFICATIONS` and the time zone receiver. The app adds nothing to its manifest.

**1. Add the dependencies.** The API uses `Answer` and `SuspendUseCase`, but the library does not export their modules:

```kotlin
implementation(platform(libs.platform.bom))
implementation(libs.platform.notification) // com.raxdenstudios:platform-notification
implementation(libs.platform.core) // com.raxdenstudios:platform-core
implementation(platform(libs.commons.bom))
implementation(libs.commons.core) // com.raxdenstudios:commons-core
```

**2. Load the library.** The receiver needs `CoroutineScopeProvider`. `CoreDILibrary` binds it. An app without `CoreDILibrary` must bind it.

```kotlin
override fun provideLibs(): List<DILibrary> = listOf(
    CoreDILibrary(),
    NotificationDILibrary(),
    // ...
)
```

**3. Attach the launcher** to every activity, before it starts. For example, in `Application.ActivityLifecycleCallbacks`:

```kotlin
override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
    if (activity is ComponentActivity) notificationPermissionLauncher.attach(activity)
}
```

**4. Bind the topic policy.** Skip this step if the app uses no topics. Without a `NotificationTopicPolicy`, topic sync is off.

```kotlin
module {
    factory {
        NotificationTopicPolicy(
            prefix = "radio_daily_utc_",
            legacyTopics = setOf(NotificationTopic("radio_daily")),
        )
    }
    // Optional: be told when the topic changes.
    factory<NotificationTopicSyncListener> {
        val tracker: NotificationTopicTracker = get()
        NotificationTopicSyncListener { sync -> tracker.topicChanged(sync) }
    }
    // Optional: send the push at an hour each user picks. See the Topics page.
    factory<NotificationTopicOffsetShift> { ReminderHourOffsetShift(preferencesRepository = get()) }
}
```

**5. Sync at app start**, on a background scope:

```kotlin
coroutineScopeProvider.default.launch { notificationTopicSyncer.sync() }
```

**6. Use the permission use cases** in ViewModels. See [Permission](docs/permission.md).

## Saved data

All values are in the module `SharedPreferences` file, not in the default file of the app. The names are public in `NotificationStorage`:

| Constant | Value | Type | Content |
|---|---|---|---|
| `PREFERENCES_NAME` | `platform_notification` | file (`MODE_PRIVATE`) | |
| `PERMISSION_REQUESTED_KEY` | `permission_requested` | Boolean | The system dialog was shown at least once. |
| `DAILY_TOPIC_KEY` | `daily_topic` | String | The topic the device is subscribed to. |
| `legacyTopicRemovedKey(topic)` | `legacy_topic_removed_<topic>` | Boolean | The device already left that legacy topic. |

If an app had its own copy of this code, it must move its old values into `platform_notification` once. Do it before the first sync or permission read, using the `NotificationStorage` constants.
If not, the module sees a first run: a permanently denied permission reads as `Requestable`, and the old topic is never left. The device could then receive each push twice.

## Public API

| Type | What it does |
|---|---|
| `NotificationDILibrary` | Koin library. It binds everything below. |
| `NotificationPermissionLauncher` | Attaches activities and shows the system dialog. |
| `NotificationPermissionState`, `NotificationPermissionDialogResult` | Permission models. |
| `GetNotificationPermissionStateUseCase`, `AreNotificationsEnabledUseCase`, `WasNotificationPermissionRequestedUseCase`, `LaunchNotificationPermissionDialogUseCase` | Permission use cases. |
| `NotificationTopic` | FCM topic value class. `NotificationTopic.utcOffset(prefix, hours)`. |
| `NotificationTopicPolicy` | App-bound prefix and legacy topics. |
| `NotificationTopicOffsetShift` | Optional, app-bound. `suspend shiftHours(): Answer<Int, Failure>`. |
| `NotificationTopicSync` | Result of a sync: `topic`, `previousTopic`, `removedLegacyTopics`, `hasChanges`. |
| `SyncNotificationTopicUseCase` | One topic sync. |
| `NotificationTopicSyncer` | A sync with logging and a listener call. |
| `NotificationTopicSyncListener` | Optional, app-bound. Called when the topic changes. |
| `NotificationTopicTimeZoneReceiver` | Manifest receiver for `TIMEZONE_CHANGED`. |
| `NotificationStorage` | Preferences file name and keys. |

`FirebaseMessaging` and the preferences file are not bound under public types, so they do not clash with app bindings.

## See also

- [platform-device](../device/docs/fcm-and-notifications.md): FCM service and showing notifications.
- [platform-core](../core/README.md)
- [Root README](../../README.md)
