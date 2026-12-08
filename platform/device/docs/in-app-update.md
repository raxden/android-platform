# In-app update

This page explains how an app checks for a new version and starts a Google Play in-app update.
Back to the [platform-device README](../README.md).

Two parts work together:

- `GetAppUpdateRequirementUseCase` says if an update is `None`, `Optional` or `Required`. It uses Firebase Remote Config.
- `InAppUpdate` runs the Play update flow.

## Step 1: publish the policy in Remote Config

Create two integer parameters. Both are `versionCode` values:

| Key | Meaning |
|---|---|
| `app_update_min_version_code` | Installs below this value must update before they use the app. |
| `app_update_recommended_version_code` | Installs below this value get an optional update. |

A missing key counts as 0. A threshold of 0 is ignored.

The values are fetched at most once per hour in release builds, and on every call in debuggable builds.
If a fetch fails, the last active values stay. So an outage never blocks the app.

## Step 2: read the requirement

`GetAppUpdateRequirementUseCase` returns an `AppUpdateRequirement`:

| Result | Meaning |
|---|---|
| `None` | The installed version is fine. |
| `Optional(installedVersionCode, recommendedVersionCode)` | Below the recommended version. |
| `Required(installedVersionCode, minVersionCode)` | Below the minimum version. A required update wins over an optional one. |

It reads the installed version and the policy at each call. It fails only if one of them cannot be read.

```kotlin
getAppUpdateRequirementUseCase(GetAppUpdateRequirementUseCase.Params).onSuccess { requirement ->
    when (requirement) {
        is AppUpdateRequirement.Required -> inAppUpdate.launch(InAppUpdateType.IMMEDIATE)
        is AppUpdateRequirement.Optional -> inAppUpdate.launch(InAppUpdateType.FLEXIBLE)
        AppUpdateRequirement.None -> Unit
    }
}
```

## Step 3: run the update with `InAppUpdate`

`InAppUpdate` is a singleton from `DeviceDILibrary`.

Attach the running activity before it is STARTED. You can do it in `Application.ActivityLifecycleCallbacks`:

```kotlin
override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
    if (activity is ComponentActivity) inAppUpdate.attach(activity)
}
```

| Member | What it does |
|---|---|
| `state: StateFlow<InAppUpdateState>` | Current state. It refreshes when the attached activity resumes, and after `check()` and `launch()`. |
| `check()` | Asks Play for a pending update. No UI. Returns `InAppUpdateInfo?`. `null` means no update. |
| `launch(type)` | Starts the flow. It ignores the configured policy. The activity must be RESUMED. |
| `completeUpdate()` | Installs a flexible update after the state is `Downloaded`. Play restarts the app. |
| `openStoreListing()` | Opens the store page. Use it when Play cannot run the flow. |

Update types:

- `IMMEDIATE`: Play shows a full-screen flow, installs the update and restarts the app. If the user leaves midway, the flow continues when the activity resumes.
- `FLEXIBLE`: the update downloads in the background. When the state is `Downloaded`, the app calls `completeUpdate()`.

`InAppUpdateState`: `Idle`, `Available(info)`, `InProgress`, `Downloading(bytesDownloaded, totalBytes)`, `Downloaded`, `Declined`, `Failed`.
`InAppUpdateLaunchResult`: `Started`, `NotAvailable`, `AlreadyInProgress`, `NotAllowed`.

```kotlin
safeLaunch {
    inAppUpdate.launch(InAppUpdateType.IMMEDIATE).onSuccess { result ->
        if (result == InAppUpdateLaunchResult.NotAvailable || result == InAppUpdateLaunchResult.NotAllowed) {
            showBlockingUpdateScreen(onUpdate = { inAppUpdate.openStoreListing() })
        }
    }
}
```

If the user declines, the state becomes `Declined`. Then show your own blocking screen.
`AlreadyInProgress` means a flexible update is already downloaded. Call `completeUpdate()`.

## Optional: rules for `check()`

Bind an `InAppUpdateConfig` to say when an update is worth offering. Both rules must hold. The default is any update:

```kotlin
single { InAppUpdateConfig(minPriority = 4, minStalenessDays = 0) }
```

`minPriority` is the `updatePriority` (0 to 5) set in Play Console.
`minStalenessDays` is the number of days since the update became available.
`InAppUpdateInfo.isRecommended` tells if the update passes these rules and Play allows it.

## See also

- [In-app review and share](in-app-review-and-share.md)
- [platform-device README](../README.md)
