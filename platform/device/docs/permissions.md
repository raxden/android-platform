# Permissions

This page explains how to check and request a runtime permission from a ViewModel.
Back to the [platform-device README](../README.md).

| Use case | What it does |
|---|---|
| `HasPermissionUseCase` | Tells if the permission is granted. It shows nothing. |
| `RequestPermissionUseCase` | Shows the system dialog. It can return `PermissionResult.Rationale`, and then the app must explain the permission itself. |
| `RequestPermissionWithRationaleUseCase` | Shows the system dialog and, when it is needed, a modal that explains the permission. It returns only `Granted` or `Denied`. |

For notifications, use [platform-notification](../../notification/README.md). It also knows when notifications are off in the system settings.

## Set up

1. Add `DeviceDILibrary()` and enable `PermissionsInitializer`. See [Activity initializers](activity-initializers.md).
2. Declare the permission in the app manifest.

The modal needs no other setup. If the app attaches its activities to the `PermissionsManager` from Koin by itself, that works too.

## Request a permission and explain it

The app gives all the texts. The library has none, because each app has its own reason to ask.

```kotlin
safeLaunch {
    requestPermissionWithRationaleUseCase(
        RequestPermissionWithRationaleUseCase.Params(
            permission = Permission.RecordAudio,
            rationale = PermissionRationale(
                title = StringResource.ResourceId(R.string.microphone_rationale_title),
                message = StringResource.ResourceId(R.string.microphone_rationale_message),
                confirmLabel = StringResource.ResourceId(R.string.microphone_rationale_confirm),
                dismissLabel = StringResource.ResourceId(R.string.microphone_rationale_dismiss),
            ),
        ),
    ).onSuccess { result ->
        when (result) {
            RequestPermissionWithRationaleUseCase.Result.Granted -> startRecording()
            RequestPermissionWithRationaleUseCase.Result.Denied -> showMicrophoneOff()
        }
    }
}
```

What happens:

1. The permission is already granted: the result is `Granted`. Nothing is shown.
2. Android can show its dialog: the result is the answer of the user.
3. The user denied the permission before, and Android wants an explanation: the modal is shown.
    - The user confirms: Android shows its dialog again, and the result is that answer.
    - The user taps the other button, goes back or taps outside: the result is `Denied`.

The modal uses the `ThemeProvider` from Koin, so it follows the app colors and dark mode.
You can call the use case from any dispatcher.

Two calls at the same time do not open two modals. The second call waits until the first one ends, and then checks the permission again.
If the first call got the permission, the second one returns `Granted` and shows nothing. If a call is cancelled, the next one goes on.

## Results

| Result | Meaning |
|---|---|
| `Granted` | The app has the permission. |
| `Denied` | The app does not have it. The user said no, closed the modal, or Android does not show its dialog any more. |
| `Answer.Failure` | The user could not be asked. |

- If the activity is destroyed while the modal is open, the result is `Denied`. Rotating the device does this too. The modal does not open again by itself.
- After the user denies a permission for good, Android shows nothing and the result is `Denied` at once. Offer a link to the app settings if the feature needs the permission.
- `failure.isNoResumedActivity()` is true when no activity is attached (for example, `PermissionsInitializer` is not enabled), or when the modal is needed and the app is not in the foreground.
- An activity is not in the foreground yet while it is being created. So call the use case from a user action, or when the screen is resumed. Do not call it from the `init` of a ViewModel.

## Moving from component-permission

This use case replaces `RequestPermissionComponent` from the `component-permission` library.

1. Remove the `component-permission` dependency and `RequestPermissionComponentDILibrary()` from `provideLibs()`.
2. Remove `RequestPermissionComponent` from the screen. The screen does not need any permission UI now.
3. Call `RequestPermissionWithRationaleUseCase` from the ViewModel. The `Granted` and `Denied` events are now the result.
4. Pass the texts in `PermissionRationale`. The `component_permission_notifications_*` strings are not in the library any more, so move them to the app if you use them.

What is different:

| | `component-permission` | `RequestPermissionWithRationaleUseCase` |
|---|---|---|
| Confirm button | Opened the app settings. | Shows the system dialog again. |
| Closing the modal | Sent no event. | Returns `Denied`. |
| Below Android 13 | Did nothing. | Works on every version. |
| Texts | Only for notifications. Other permissions crashed when the modal was needed. | The app gives them, for any permission. |

## See also

- [Activity initializers](activity-initializers.md)
- [platform-notification](../../notification/README.md)
- [platform-device README](../README.md)
