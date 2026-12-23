[← platform-announcement](../README.md)

# How it works

## Flow

1. FCM wakes the app. platform-device's `FCMMessagingService` calls the app's `FCMNotificationMapper`.
2. The mapper sees `type: "announcement"` in `data.payload` and calls `AnnouncementMessageHandler.handle(message)`.
3. The handler parses the payload (`AnnouncementPayloadParser`) and tracks `notification_message_received`.
4. It finds the origin, `Broadcast` or `Direct` (`AnnouncementOrigin.of`, [below](#direct-messages)).
5. It decides (`DecideAnnouncementUseCase`, rules in `AnnouncementRules`). The reads are bounded to 10 s.
6. On "show", it posts the notification with platform-device's `SendNotificationUseCase`. Only when the post works
   is the announcement recorded as shown and `notification_shown` tracked.
7. It returns `null` to the platform service, so the service posts nothing more.

The handler blocks the FCM worker thread while it works (`runBlocking` on the IO dispatcher), so everything is saved
before the callback returns.

## Rules

Checked in this order. The first one that fails gives the skip reason (`notification_skipped`, param `reason`):

| # | Rule | Reason |
|---|---|---|
| 0 | The payload has a valid `id` and a readable `audience` | `invalid_payload` |
| 1 | The app can post notifications (`AreNotificationsEnabledUseCase`) | `permission_denied` |
| 2 | The remote switch is on (`AnnouncementsEnabledProvider`) | `disabled_remotely` |
| 3 | The user switch is on (`AnnouncementUserToggle`) | `turned_off` |
| 4 | The device is in the `audience` | `not_in_audience` |
| 5 | There is text in the app language or in English | `missing_text` |
| 6 | Broadcast only: local time is 09:00–20:59 | `outside_delivery_window` |
| 7 | Broadcast only: no broadcast was shown today | `already_shown_today` |
| 8 | Broadcast only: this `id` was never shown | `already_shown_id` |
| 9 | The app's `AnnouncementExtraRule`, if bound, has no objection | the reason it returns (SquareBits: `deferred_to_reminder`) |

Other reasons:

- `unavailable`: the reads failed or took more than 10 s, posting failed for another reason, or code bound by the
  app threw an exception (it is logged; it never crashes the process).
- `permission_denied` also when posting fails because the permission was removed after the check
  (`Failure.Unauthorized`).

Notes:

- Only a **shown** broadcast uses the day. A broadcast skipped for any reason leaves the day free for the next one.
- A broadcast shown on a later day than today (the clock was moved back) also counts as "today": the clock never
  allows a second broadcast.
- The daily limit is the module's own. A reminder of the app never blocks an announcement.
- A skipped announcement is not kept for later: each message has one chance.

## Storage

The module's own `SharedPreferences` file, `platform_announcement`:

| Key | Type | Value |
|---|---|---|
| `last_broadcast_day` | Long | Local day (epoch day) of the last broadcast shown |
| `shown_ids` | String | Ids of the last broadcasts shown, oldest first, joined with `,`. At most 50; the oldest is dropped |

- Only broadcasts are saved. A direct message saves nothing.
- Writes use `commit()`, so they are on disk before the FCM callback returns.
- A value that cannot be read (wrong type, a bad id in the list) is read as empty. It never blocks announcements.

## Direct messages

A message sent to one device token is a test. It skips rules 6, 7 and 8, and is not saved. Rules 1 to 5 and 9 still
apply: a test with the user switch off shows nothing.

`AnnouncementOrigin.of(from, message)` says `Direct` when **both** are true:

- `RemoteMessage.from` is set and does not start with `/topics/`, **or** the payload has `direct: true`;
- the message has no `audience`.

A message with an `audience` is always a broadcast, so a sender's mistake cannot bypass the limits on many devices.

Why two signals: FCM sets `from` to `/topics/<topic>` for a topic send, and to the sender id for a token send. The
`direct` field is a backup that only the sender sets on token sends.

**Send to many devices only through a topic.** Any `from` that is not `/topics/...` counts as direct when the message
has no `audience`, so it skips the limits on every device that gets it.

**Not proven yet:** what `from` holds for a **condition** send (`'a' in topics || 'b' in topics`), or for another send
to many devices such as a Firebase console campaign, has not been checked on a device. If it is not `/topics/...`,
such a send counts as direct. Until RadioSquare checks it on a device, send broadcasts to a single `topic`, never to
a condition. This page will say which signal was proven.

## Topic

- One topic per app (`AnnouncementConfig.topic`), the same for every language and version. The audience is checked
  on the device.
- `AnnouncementTopicInitializer` runs `SyncAnnouncementTopicUseCase` at every process start and on every change of
  the user switch: join while it is on, leave while it is off. It does not look at the permission.
- `AnnouncementConfig.legacyTopics` are left after the topic is joined, and when the switch goes off.
- A failed sync is logged and retried on the next start or switch change.
- platform-notification's UTC offset topic sync never leaves this topic.

## Analytics

The same events as SquareBits, sent with the app's `FirebaseAnalytics` (platform-consent turns collection on or off):

| Event | Params |
|---|---|
| `notification_message_received` | `type` = `announcement`, `campaign_id` |
| `notification_shown` | `type` = `announcement`, `tier_days` = `0`, `campaign_id` |
| `notification_skipped` | `type` = `announcement`, `campaign_id`, `reason` |

`campaign_id` is `unknown` when the payload has no valid `id`.
