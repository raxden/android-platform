# platform-device

Device-level features for apps: logging, startup initializers, in-app update, review and share, Firebase Cloud Messaging (FCM), notifications, location and permissions.
Back to the [root README](../../README.md).

## What is inside

| Area | Main classes | Page |
|---|---|---|
| Logging | `FirebaseCrashlyticsTree`, `TimberCoroutineLogger` | [Logging](docs/logging.md) |
| Startup initializers | `TimberInitializer`, `CoroutineLoggerInitializer`, `CrashlyticsInitializer`, `FCMTokenInitializer` | [Startup initializers](docs/startup-initializers.md) |
| Activity initializers | `PermissionsInitializer`, `EngagementPromptsInitializer`, `EngagementPromptsActivityFilter` | [Activity initializers](docs/activity-initializers.md) |
| In-app update | `RequestAppUpdateUseCase`, `InAppUpdate`, `GetAppUpdateRequirementUseCase` | [In-app update](docs/in-app-update.md) |
| In-app review and share | `InAppReview`, `InAppShare` | [In-app review and share](docs/in-app-review-and-share.md) |
| Permissions | `RequestPermissionWithRationaleUseCase`, `RequestPermissionUseCase`, `HasPermissionUseCase` | [Permissions](docs/permissions.md) |
| FCM and notifications | `FCMMessagingService`, FCM use cases, `SendNotificationUseCase` | [FCM and notifications](docs/fcm-and-notifications.md) |

## Set up

1. Firebase must be set up in the app (`google-services.json` and the Google Services plugin).
2. Add `DeviceDILibrary()` to `provideLibs()`:

    ```kotlin
    override fun provideLibs(): List<DILibrary> = listOf(
        CoreDILibrary(),
        DeviceDILibrary(),
        // ...
    )
    ```

3. Enable the initializers you need in the manifest. They are all opt-in. See the pages above.

## What `DeviceDILibrary` binds

Do not bind these again in the app.

| Group | Types |
|---|---|
| Firebase | `FirebaseAnalytics` (singleton). |
| In-app | `InAppUpdate`, `InAppShare`, `InAppReview` (singletons), `InAppUpdateTracker`, `InAppShareTracker`, `InAppReviewTracker`. |
| Permissions | `PermissionsManager` (singleton), `PermissionRepository`, `HasPermissionUseCase`, `RequestPermissionUseCase`, `RequestPermissionWithRationaleUseCase`. |
| Location | `LocationRepository`, `GetLastLocationUseCase`. |
| App | `GetAppVersionUseCase`, `GetLastAccessUseCase`, `UpdateLastAccessUseCase`, `GetAppUpdateRequirementUseCase`, `RequestAppUpdateUseCase` (singleton). |
| FCM and notifications | `GetFCMTokenUseCase`, `SaveFCMTokenUseCase`, `SubscribeFCMTopicUseCase`, `SendNotificationUseCase` and their repositories. |

All use cases implement `SuspendUseCase` from [platform-core](../core/README.md). Their `Params` are listed here:

| Use case | Params | Result |
|---|---|---|
| `HasPermissionUseCase` | `Params(permission)` | `Boolean` |
| `RequestPermissionUseCase` | `Params(permission)` | `PermissionResult` |
| `RequestPermissionWithRationaleUseCase` | `Params(permission, rationale)` | `Result`: `Granted` or `Denied` |
| `GetLastLocationUseCase` | `Params` | `Location(latitude, longitude)` |
| `GetAppVersionUseCase` | `Params` | `String` (version name) |
| `GetLastAccessUseCase` | `Params` | `Long` (epoch millis) |
| `UpdateLastAccessUseCase` | `Params` | `Unit`. It saves the current time. |
| `GetAppUpdateRequirementUseCase` | `Params` | `AppUpdateRequirement`: `None`, `Optional` or `Required` |
| `RequestAppUpdateUseCase` | `Params` | `Unit`. It returns when the app can be used. |

`Permission` and `PermissionResult` come from commons-permissions.
The location use case needs the fine or coarse location permission. The app must ask for it first.

## Debug and release builds

The library `BuildConfig.DEBUG` is always false for apps. So the library reads `ApplicationInfo.FLAG_DEBUGGABLE` at run time.
In a debuggable app:

- `InAppUpdate` is a debug version. It never finds an update, and only `openStoreListing()` works.
- `InAppReview` goes straight to the Play Store page, because the review flow needs Play.
- Remote Config for the update policy is fetched on every call.

## Strings

The module has strings for the in-app share prompt (`in_app_share_prompt_title`, `_message`, `_positive`, `_negative`).
It also has strings for the update screens (`in_app_update_required_*` and `in_app_update_ready_*`).
They are translated to `ca-rES`, `de`, `en`, `es`, `fr`, `in`, `it`, `nl`, `pl`, `pt`, `pt-rPT`, `ru` and `tr`. An app can override them in its own `strings.xml`.

The permission rationale modal has no strings here. The app gives them. See [Permissions](docs/permissions.md).

## See also

- [platform-core](../core/README.md)
- [platform-engagement](../engagement/README.md): uses `InAppReview` and `InAppShare`.
- [Root README](../../README.md)
