# platform-engagement

This module asks the user to rate the app (Google Play in-app review) or to share it, at good moments and without nagging.
Back to the [root README](../../README.md).

The app only says "something good just happened". The engine decides if it asks, what it asks for, and when it may ask again.

```kotlin
engagementUseCase(EngagementUseCase.Params(origin = "favourite_added"))
```

## Main ideas

| Concept | What it is | Example |
|---|---|---|
| Origin | The name of the good moment. Each origin has its own counter. | `"favourite_added"` |
| Milestone | A count on which it is worth asking. The app can define it (`EngagementEligibility`). | The 3rd time, then every 10th |
| Policy | Global limits so the user is not bothered (`EngagementPolicy`). The app can change them. | A review at most 3 times, 90 days apart |
| Pending | A milestone that was reached but could not be shown. It is offered on the next call, for 48 hours. | A favourite added from a notification while the app is closed |

In short: each call adds 1 to the counter of its origin.
If it is a milestone (or a recent one is pending) and the policy allows it, the engine shows the review. If that is not possible, it shows the share prompt.

More detail:

- [How it works](docs/how-it-works.md): the flow, the rules, the results and the analytics events.
- [Examples](docs/examples.md): six cases with timelines.
- [Stored data](docs/data.md): `EngagementData`, the database and backup.

## Set up

1. Load the libraries. `DeviceDILibrary` gives `InAppReview`, `InAppShare` and the `FirebaseAnalytics` used for the engine's events.

    ```kotlin
    override fun provideLibs(): List<DILibrary> = listOf(
        DeviceDILibrary(),
        EngagementDILibrary(),
    )
    ```

2. Attach the activities. The prompts need the running activity. The easy way is to enable `EngagementPromptsInitializer` of `platform-device`.
   See [Activity initializers](../device/docs/activity-initializers.md). Koin must be started with `DeviceDILibrary` loaded.

3. Call the engine at positive moments. Use a different origin for each moment.

## Optional settings

Define your own milestones and share text:

```kotlin
module {
    factory<EngagementEligibility> {
        MilestoneEngagementEligibility(
            milestones = mapOf(
                "favourite_added" to Milestones(early = setOf(3), step = 10),          // 3, 10, 20...
                "long_listening_session" to Milestones(early = setOf(1, 3), step = 5), // 1, 3, 5, 10...
            ),
        )
    }
    factory<ShareContentProvider> {
        StringResShareContentProvider(
            context = androidContext(),
            subject = R.string.share_subject,
            text = R.string.share_text,
        )
    }
}
```

- `Milestones(early, step)` is a milestone on every count in `early` and on every multiple of `step`.
- An origin that is not in the table is never a milestone. This is useful for an origin like `"app_foreground"` that only shows pending prompts.
- `StringResShareContentProvider` uses `subject` as it is. It formats `text` with the release package name (the application id without the debug suffix), for example `"Download it now! https://play.google.com/store/apps/details?id=%s"`.
- For other cases, implement `EngagementEligibility` or `ShareContentProvider` yourself.

Defaults: a milestone on the 3rd count and on every 10th. The share text has the app name and the Play Store link (strings `engagement_share_subject` and `engagement_share_text`, which an app can override).

Change the limits by binding `EngagementPolicy` in a module loaded after `EngagementDILibrary`:

```kotlin
module {
    factory {
        EngagementPolicy(
            shareCooldown = 60.days,
            minInstallAge = 7.days,
        )
    }
}
```

Set `maxReviewAttempts` or `maxShareDeclines` to `0` to turn that prompt off.
This policy is read once, when `EngagementUseCase` is first created.

To read the limits from Remote Config, bind `EngagementPolicyProvider` instead. It is a `suspend` function, asked on every call, so it can wait for the fetch:

```kotlin
module {
    factory<EngagementPolicyProvider> { RemoteEngagementPolicyProvider(get()) }
}
```

The app owns the keys, their defaults and their valid ranges. If the provider throws, that call uses the default limits. See the KDoc of `EngagementPolicyProvider` for an example.

## Tips

- Call the engine after something the user liked (a finished session, an alarm that worked). Do not call it when the app opens.
- Also call it when the app returns to the foreground, with an origin that is never a milestone. Then pending prompts are shown.
- Call `MarkAppAsRatedUseCase` whenever you open the Play Store page to rate.

## Public API

| Type | What it does |
|---|---|
| `EngagementDILibrary` | Koin library. It binds all of the below. |
| `EngagementUseCase` (`Params(origin)`) | Counts the origin and shows a prompt when allowed. Returns `EngagementResult`. |
| `MarkAppAsRatedUseCase` | Saves that the user rated. The review is never asked again. |
| `ObserveEngagementDataUseCase` | A `Flow` of `EngagementData`. |
| `RateAppUseCase`, `ShareAppUseCase` | Show the review or the share prompt directly. `ShareAppUseCase.Params(withPrompt)` chooses the version with the question sheet. |
| `EngagementEligibility`, `MilestoneEngagementEligibility`, `Milestones` | Milestone rules. |
| `ShareContentProvider`, `StringResShareContentProvider` | Share text. |
| `EngagementPolicy` | Limits and waiting times. |
| `EngagementPolicyProvider` | Gives the limits on each call. Bind it to read them from Remote Config. |

## See also

- [platform-device](../device/README.md): `InAppReview`, `InAppShare`.
- [Root README](../../README.md)
