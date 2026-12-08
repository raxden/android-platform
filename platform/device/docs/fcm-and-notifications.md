# FCM and notifications

This page explains how `platform-device` handles Firebase Cloud Messaging (FCM) messages and shows notifications.
For notification permission and topics, see [platform-notification](../../notification/README.md).
Back to the [platform-device README](../README.md).

## FCMMessagingService

The module manifest declares `com.raxdenstudios.platform.device.service.FCMMessagingService`. The app adds nothing.
It needs Koin to be started and `DeviceDILibrary` loaded.

| Callback | What it does |
|---|---|
| `onNewToken` | Saves the new token with `SaveFCMTokenUseCase`. |
| `onMessageReceived` | Maps the message with `FCMNotificationMapper`, then shows it with `SendNotificationUseCase`. |
| `onDeletedMessages` | Only tracks the event. |

`FCMNotificationMapper` takes the title and the body from the notification part of the message, or from the `title` and `body` keys of the data.
It uses the channel id `channel_id` with the name `channel_name`.
Events are sent to `FCMMessagingTracker`.

## Use cases

| Use case | Params | What it does |
|---|---|---|
| `GetFCMTokenUseCase` | `Params` | Returns the FCM token. |
| `SaveFCMTokenUseCase` | `Params(token)` | Saves the token. |
| `SubscribeFCMTopicUseCase` | `Params(topic)` | Subscribes to a topic. |
| `SendNotificationUseCase` | `Params(notificationData)` | Shows a notification. |

## Show a notification

`NotificationData` describes the notification:

```kotlin
NotificationData(
    id = 1,
    smallIcon = R.drawable.ic_notification,
    contentTitle = "Title",
    contentText = "Text",
    channel = NotificationChannel("my_channel", "My channel", NotificationManager.IMPORTANCE_DEFAULT),
    contentIntent = pendingIntent,
)
```

Other fields: `bigText`, `priority`, `autoCancel` (default true) and `actions` (`NotificationData.Action(icon, title, intent)`).
The notification channel is created the first time it is needed.

```kotlin
sendNotificationUseCase(SendNotificationUseCase.Params(notificationData))
```

## See also

- [Startup initializers](startup-initializers.md): `FCMTokenInitializer` logs the token in debug apps.
- [platform-notification](../../notification/README.md)
- [platform-device README](../README.md)
