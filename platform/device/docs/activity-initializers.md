# Activity initializers

This page explains two initializers that attach platform components to every `ComponentActivity`.
Back to the [platform-device README](../README.md).

| Initializer | Attaches | Filter |
|---|---|---|
| `PermissionsInitializer` | commons `PermissionsManager` | None. Every activity. |
| `EngagementPromptsInitializer` | `InAppReview` and `InAppShare` | `EngagementPromptsActivityFilter` from Koin. Every activity if none is bound. |

Each one registers `Application.ActivityLifecycleCallbacks`. It attaches in `onActivityCreated`, before the activity is STARTED. The components need this.

## Enable them

The library manifest does not declare them. They need Koin bindings from `DeviceDILibrary`. If every user of the module got them, an app without that setup would crash on its first activity.

```xml
<provider
    android:name="androidx.startup.InitializationProvider"
    android:authorities="${applicationId}.androidx-startup"
    android:exported="false"
    tools:node="merge">
    <meta-data
        android:name="com.raxdenstudios.platform.device.initializer.PermissionsInitializer"
        android:value="androidx.startup" />
    <meta-data
        android:name="com.raxdenstudios.platform.device.initializer.EngagementPromptsInitializer"
        android:value="androidx.startup" />
</provider>
```

## Koin

They do not depend on the app Koin initializer. `create` only registers the callbacks.
The components come from Koin when the first activity is created. That is after all initializers and `Application.onCreate`.
The app must start Koin, with `DeviceDILibrary` loaded, before that. If Koin is not started, the callback throws.

## Choose the activities for the prompts

Bind an `EngagementPromptsActivityFilter` to keep review and share prompts off some screens, for example a full-screen alarm.
A milestone reached on such a screen stays pending in the engagement engine.

```kotlin
module {
    single { EngagementPromptsActivityFilter { activity -> activity !is AlarmRingingActivity } }
}
```

The filter is read from Koin once. Its `accepts(activity)` runs for every created activity. The default is `EngagementPromptsActivityFilter.All`.

## Permission rationale

`RequestPermissionWithRationaleUseCase` shows its modal on the activities attached to the `PermissionsManager` from Koin.
So `PermissionsInitializer` is all it needs. See [Permissions](permissions.md).

## Order

`dependencies()` is empty in both. App Startup gives no order between them or between them and the app callbacks.
The components do not depend on each other. Attach app-specific helpers (for example a notification permission launcher) in an initializer of the app.

## Do not attach twice

If the app has its own copy of these initializers, replace their manifest entries with the platform ones.
Keep only the app-specific attaches in an app initializer. If both stay, every activity is attached twice.

## See also

- [In-app review and share](in-app-review-and-share.md)
- [Permissions](permissions.md)
- [platform-engagement](../../engagement/README.md)
- [platform-device README](../README.md)
