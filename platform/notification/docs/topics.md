# Notification topics

This page explains how `platform-notification` keeps the device in the FCM topic of its UTC offset.
Back to the [platform-notification README](../README.md).

## The idea

The server sends a push to the topic of an offset `X` when it is its target hour (for example 19:00) at `UTC+X`.
The device listens to the topic of its own offset. So every user gets the push at the same local hour.

A topic name is a prefix plus a suffix: `p1` for +1, `m5` for -5, `0` for zero. Example: `radio_daily_utc_p1`.
`NotificationTopic.utcOffset(prefix, hours)` builds it. Hours are clamped to -12..+14.

## What a sync does

`SyncNotificationTopicUseCase` returns `NotificationTopicSync(topic, previousTopic, removedLegacyTopics)`.
`hasChanges` is true when the topic changed or a legacy topic was left.

Rules:

- The offset comes from `Clock.systemDefaultZone()` at each sync, at the current time. So daylight saving time counts.
- The offset is rounded to the nearest whole hour (+5:30 gives +6, -3:30 gives -3).
- Without a bound `NotificationTopicPolicy`, the use case fails and changes nothing. The syncer and the receiver do nothing (a debug log).
- All syncs use one shared lock. The app-start sync and the receiver sync never run at the same time.
- If the saved topic cannot be read, the sync fails without subscribing or saving.
- The topic is subscribed on every sync, even if it did not change. So a subscription that FCM lost is restored.
- When the topic changed, the new topic is subscribed first, then the old one is left. The new topic is saved only after the old one is left. A failure is retried on the next sync.
- Each entry of `legacyTopics` is left once and remembered. A failure is retried on the next sync and does not fail this one. A legacy topic equal to the current one is never left.
- FCM calls stop after 10 seconds (the platform-core task timeout), so a sync never hangs when offline.

`NotificationTopicSyncer.sync()` runs the use case, logs failures, and calls `NotificationTopicSyncListener.onTopicChanged(sync)` when there are changes.

## Time zone receiver

`NotificationTopicTimeZoneReceiver` is in the module manifest (`TIMEZONE_CHANGED`, not exported).
It runs the syncer with `goAsync` on `CoroutineScopeProvider.default` and gives up after 8 seconds.

Daylight saving changes send no broadcast. The next process start picks them up. Until then, the device keeps the topic of the old offset.

## Per-user hour (offset shift)

Some apps let each user choose the hour of the push. Bind a `NotificationTopicOffsetShift` for this.

A device at offset `O`, with a server target hour `T`, and a user who wants the push at hour `H`, must listen to `X = O + (T - H)`.
The result is brought into -12..+14 by adding or removing whole days (24 hours).
The app returns `T - H`. The library adds the device offset and does the rest:

```kotlin
internal class ReminderHourOffsetShift(
    private val preferencesRepository: PreferencesRepository,
) : NotificationTopicOffsetShift {

    override suspend fun shiftHours(): Answer<Int, Failure> =
        preferencesRepository.getReminderHour().then { hour -> SERVER_HOUR - hour }

    private companion object {
        const val SERVER_HOUR = 19
    }
}
```

Examples with `T = 19`:

| Device offset `O` | Wanted hour `H` | `O + (19 - H)` | Topic |
|---|---|---|---|
| +1 | 19 | +1 | `<prefix>p1` (same as no shift) |
| +1 | 8 | +12 | `<prefix>p12` |
| +9 | 7 | +21 | `<prefix>m3` (21 - 24) |
| -10 | 20 | -11 | `<prefix>m11` |
| -12 | 20 | -13 | `<prefix>p11` (-13 + 24) |

Notes:

- The shift is read at each sync, inside the lock. If it cannot be read, the sync fails without subscribing or saving.
- Bind it as a `factory`. The order of modules does not matter.
- The library syncs only at app start and on time zone changes. So the app must call `notificationTopicSyncer.sync()` after the user changes the hour.

## See also

- [Permission](permission.md)
- [platform-notification README](../README.md)
