# In-app review and share

This page explains `InAppReview` and `InAppShare`. Both come from `DeviceDILibrary` as singletons.
Most apps do not call them directly. [platform-engagement](../../engagement/README.md) decides when to use them.
Back to the [platform-device README](../README.md).

## Attach the activity

Both need the running activity, attached before it is STARTED.
The simple way is to enable `EngagementPromptsInitializer`. See [Activity initializers](activity-initializers.md).
Otherwise, attach it yourself:

```kotlin
override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
    if (activity !is ComponentActivity) return
    inAppReview.attach(activity)
    inAppShare.attach(activity)
}
```

The activity is held weakly. You do not need to detach.
Both work only while the activity is in the foreground (RESUMED). An activity that is alive but in the background counts as none, and the call returns a `Failure`.
Check that case with `failure.isNoResumedActivity()`. Do not compare the failure type or its message.

## InAppReview

`InAppReview.launch()` starts the Google Play review flow.

- Play limits how many times the dialog can show. Play does not tell if it was shown.
- So `Answer.Success` only means the flow was started. It does not mean the user saw a dialog.
- `Answer.Failure` means the flow could not start (no resumed activity, or a request error). You can then open the Play Store page.
- The review data is prefetched when an activity is attached.
- In a debuggable app, it opens the Play Store page directly.

```kotlin
safeLaunch {
    inAppReview.launch().onFailure {
        context.startActivity(intentFactory.build(IntentType.PlayStore))
    }
}
```

## InAppShare

Android has no Play-style share API. `InAppShare` wraps the system share sheet and reports which app the user picked.

| Method | What it does |
|---|---|
| `launch(content)` | Shows a bottom sheet that asks "Share the app?". If the user accepts, it opens the system share sheet. |
| `share(content)` | Opens the system share sheet directly. |

`InAppShareContent(subject, text, chooserTitle = null)` is the content.

`InAppShareResult`:

- `TargetChosen(packageName)`: the user picked an app. The system does not say if the content was sent.
- `Dismissed`: the user closed the share sheet.
- `Declined`: the user rejected the question sheet (only for `launch`).

```kotlin
safeLaunch {
    inAppShare.launch(InAppShareContent(subject = "My app", text = "Try it: $url"))
        .onSuccess { result ->
            if (result is InAppShareResult.TargetChosen) markAsShared()
        }
}
```

The question sheet uses the `ThemeProvider` from Koin, so it follows the app colors and dark mode.
Its texts are the strings `in_app_share_prompt_*`. An app can override them.

### Analytics events

`InAppShare` logs these Firebase Analytics events:

| Event | Params | When |
|---|---|---|
| `in_app_share_prompt_shown` | none | The question sheet of `launch` is shown. |
| `in_app_share_prompt_accepted` | none | The user accepts the question sheet. |
| `in_app_share_prompt_declined` | none | The user rejects or closes the question sheet. |
| `in_app_share_target_chosen` | `package_name` (only when the system reports it) | The user picks an app in the share sheet. |
| `in_app_share_dismissed` | none | The user closes the share sheet without picking an app. |
| `in_app_share_failed` | `reason`: `no_activity`, `already_in_progress` or `error` | The sheet could not be shown. |

`launch` does not log `in_app_share_failed` with `no_activity`. This automatic prompt often runs while the app is in the background, and the caller tries again later.
So it is not a real failure. [platform-engagement](../../engagement/README.md) logs `engagement_share_deferred` for it instead.
`share` is started by the user, so it still logs `no_activity`.

## See also

- [Activity initializers](activity-initializers.md)
- [In-app update](in-app-update.md)
- [platform-engagement](../../engagement/README.md)
- [platform-device README](../README.md)
