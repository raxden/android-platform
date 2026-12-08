# Notification permission

This page explains how `platform-notification` reads the notification permission and shows the system dialog.
Back to the [platform-notification README](../README.md).

## States

`NotificationPermissionState` has four values:

| State | Meaning | What the app can do |
|---|---|---|
| `Granted` | Notifications can be posted. | Nothing. |
| `Requestable` | Android 13+, not granted, and the system dialog can still show (never asked, or denied once). | Show your own explanation, then call `LaunchNotificationPermissionDialogUseCase`. |
| `Blocked` | Android 13+, not granted, and the dialog does not show any more. | Send the user to the system settings. |
| `Disabled` | Notifications are off in the system settings. This happens below Android 13, or on Android 13+ with the permission granted. | Send the user to the system settings. |

`isGranted` is true only for `Granted`. `isRuntimePermissionMissing` is true for `Requestable` and `Blocked`.

Android does not tell "never asked" from "denied for good". So the module remembers if the dialog was ever shown (key `permission_requested`).
Read it with `WasNotificationPermissionRequestedUseCase`.

## Use cases

| Use case | Returns |
|---|---|
| `GetNotificationPermissionStateUseCase` | The current `NotificationPermissionState`. The rationale is read from the top attached activity. |
| `AreNotificationsEnabledUseCase` | If notifications can be posted now. It uses only the application context, so it is safe in the background (for example while handling an FCM message). |
| `WasNotificationPermissionRequestedUseCase` | If this app ever showed the system dialog. Use it to prompt only users who were never asked. |
| `LaunchNotificationPermissionDialogUseCase` | `NotificationPermissionDialogResult(state, isDialogShown)`. |

All use `Params` objects, for example `GetNotificationPermissionStateUseCase.Params`.

`LaunchNotificationPermissionDialogUseCase` shows the dialog only when the state is `Requestable` and an attached activity is alive.
Otherwise it returns the current state with `isDialogShown = false`. Report an answer only when `isDialogShown` is true. Call it from the main thread.

```kotlin
safeLaunch {
    launchNotificationPermissionDialogUseCase(LaunchNotificationPermissionDialogUseCase.Params)
        .onSuccess { result -> if (result.isDialogShown) tracker.permissionAnswered(result.state) }
}

safeLaunch {
    wasNotificationPermissionRequestedUseCase(WasNotificationPermissionRequestedUseCase.Params)
        .onSuccess { requested -> if (!requested) showNotificationsPrompt() }
}
```

## The launcher

`NotificationPermissionLauncher` is a singleton. It keeps the attached activities and shows the dialog on the top one.

| Member | What it does |
|---|---|
| `attach(activity)` | Adds a `ComponentActivity`. Call it before the activity starts. |
| `areNotificationsEnabled()` | Notifications can be posted. |
| `isRuntimePermission()` | True on Android 13+. |
| `isPermissionGranted()` | True if granted, or if no runtime permission is needed. |
| `shouldShowRationale()` | The system rationale flag. |
| `suspend launch()` | Shows the system dialog. Returns a `Boolean`. |

Unlike `PermissionsManager` of commons-permissions, the launcher also shows the dialog after a first denial. That is the second and last chance Android gives.
So call it only after your own explanation, when the user chose to turn notifications on.

## See also

- [Topics](topics.md)
- [platform-notification README](../README.md)
