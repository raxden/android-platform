# In-app update

This page explains how an app forces or offers an update to a new version, with Google Play in-app updates.
Back to the [platform-device README](../README.md).

`RequestAppUpdateUseCase` does everything: it checks the policy, runs the flow of Play and shows the screens over the app.
The app adds nothing to its UI.

## Step 1: publish the policy in Remote Config

Create two integer parameters. Both are `versionCode` values:

| Key | Meaning |
|---|---|
| `app_update_min_version_code` | Installs below this value must update before they use the app. |
| `app_update_recommended_version_code` | Installs below this value get an optional update. |

A missing key counts as 0. A threshold of 0 is ignored.

The values are fetched at most once per hour in release builds, and on every call in debuggable builds.
If a fetch fails, the last active values stay. So an outage never blocks the app.

## Step 2: attach the main activity

Attach it in `onCreate`, before it is STARTED. Do it also when the activity is created again:

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    inAppUpdate.attach(this)
    // ...
}
```

If no activity is attached, the use case waits for one. So if you forget this step, nothing is shown and the call
never returns when there is an update.
If the app has more activities, attach them too: the required update screen follows the attached activity on screen.

## Step 3: call the use case

Call it from the ViewModel of the main screen, each time the screen resumes. Simultaneous calls are queued.

```kotlin
private fun onResumed() = safeLaunch {
    requestAppUpdateUseCase(RequestAppUpdateUseCase.Params)
        .onFailure { failure -> Timber.w("Unable to request the app update: ${failure.message}") }
}
```

| Policy | What happens | When it returns |
|---|---|---|
| Nothing to update | Nothing is shown. | At once. |
| Optional update | Play asks the user, once per process. It is not asked again if Play could not start. The download runs in the background. When it finishes, a dialog offers "Restart" or "Later", on any screen of an attached activity. | When Play has answered the request. It does not wait for the download. |
| Required update | A full screen blocks the app, and the immediate flow of Play starts once. | When the policy does not require the update any more. |

The required update screen:

- "Update" starts the flow of Play again. If the update is already downloaded, it installs it.
- If Play cannot run the flow, "Update" opens the store page. The store only opens after a tap.
- Going back sends the app to the background. It never opens the app behind the screen.
- After a rotation the screen is shown again, and the flow of Play does not start again by itself.
- The policy is read again each time the app comes back. If the minimum version goes down, the screen goes away.
- If the policy cannot be read, the screen stays. If it was not on screen, an outage never blocks the app.

The call lives in the scope of the ViewModel. If that scope is cancelled, the screen goes away.
So use a ViewModel that lives as long as the activity, and do not cancel the last call to make a new one.

### Hold back other prompts

The screen covers the dialogs that are already open. But a dialog that the app opens later is drawn over it.
If the app opens sheets or tips by itself, ask for the requirement first:

```kotlin
private fun onResumed() = safeLaunch {
    val requirement = getAppUpdateRequirementUseCase(GetAppUpdateRequirementUseCase.Params).getValueOrNull()
    updateRequired(requirement is AppUpdateRequirement.Required)
    requestAppUpdateUseCase(RequestAppUpdateUseCase.Params)
    updateRequired(false)
}
```

## Change the look and the texts

The screens use the `ThemeProvider` of the app. The picture of the required update screen is a parameter:

```kotlin
DeviceDILibrary(appUpdateIllustration = { HeroIllustration(imageVector = HeroIllustrations.Update) })
```

To change a text, declare the same key in the `strings.xml` of the app, in every language. `%1$s` is the name of the app.

| Key | Where |
|---|---|
| `in_app_update_required_title`, `_message` (`%1$s`), `_action` | Required update screen |
| `in_app_update_ready_title`, `_message` (`%1$s`), `_restart`, `_later` | Downloaded update dialog |

## Analytics events

| Event | When | Params |
|---|---|---|
| `in_app_update_required_shown` | The required update screen appears. Not again after a rotation. | `installed_version_code`, `min_version_code` |
| `in_app_update_required_clicked` | Tap on "Update" | |
| `in_app_update_restart_clicked` | Tap on "Restart" | |
| `in_app_update_restart_dismissed` | "Later", back or a tap outside the dialog | |

The flow of Play has its own `in_app_update_*` events (launched, accepted, declined, downloaded...).

## Try it

A debuggable build never gets an update from Play. A required update shows its screen, and "Update" opens the store page.
To test the flow of Play, use a build installed from Play, for example with internal app sharing.

## Build your own flow

The two parts under the use case are public too. Use them only if the screens above are not enough.

### Read the requirement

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

### Run the update with `InAppUpdate`

`InAppUpdate` is a singleton from `DeviceDILibrary`.

Attach the running activity before it is STARTED. You can also do it in `Application.ActivityLifecycleCallbacks`:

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

### Optional: rules for `check()`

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
