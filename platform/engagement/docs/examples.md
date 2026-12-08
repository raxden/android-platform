# Examples

This page shows six cases of the engagement engine.
They use the default rule: a milestone on the 3rd count and then on the 10th, 20th, 30th and so on.
Back to the [platform-engagement README](../README.md). The rules are in [How it works](how-it-works.md).

## Case 1: the happy path

Ana installs the app and adds stations to her favourites.

| When | Favourite number | Milestone? | What Ana sees |
|---|---|---|---|
| Day 0 | 1, 2, 3 | The 3rd: yes | Nothing. The app is less than 3 days old. It is not kept pending. |
| Day 4 | 10 | Yes | The Google Play rating dialog. Result: `ReviewLaunched`. |
| Day 10 | 20 | Yes | Nothing. The review was less than 14 days ago. |
| Day 20 | 30 | Yes | The "Share the app?" question. |

## Case 2: a loyal user

A user reaches a milestone almost every day.

| Day | Prompt | Why now |
|---|---|---|
| 0 to 2 | None | The app is less than 3 days old. |
| 3 | Review 1 | The first milestone after day 3. |
| 17 | Share, "Not now" (decline 1) | 14 days after the review. |
| 47 | Share, "Not now" (decline 2) | 30 days after the last share prompt. Never offered again. |
| 93 | Review 2 | 90 days after review 1. |
| 183 | Review 3 | 90 days after review 2. Never asked again. |

That is 5 prompts in 6 months, never two within 14 days.

## Case 3: the milestone happens while the app is closed

Ana marks a favourite from the player notification. The app is in the background, so there is no screen for the review.
The milestone stays pending for 48 hours.

```mermaid
sequenceDiagram
    participant N as Notification
    participant E as Engine
    participant App as App (foreground)
    N->>E: engagement("favourite_added"), a milestone
    E->>E: review: no resumed activity
    E->>E: share: not possible either
    E-->>N: ReviewUnavailable, pending = now
    App->>E: engagement("app_foreground"), not a milestone
    E->>E: but a recent one is pending
    E-->>App: shows the review, ReviewLaunched, pending cleared
```

If Ana comes back 3 days later, the pending prompt has expired. Nothing is shown and it is dropped.
Only a new milestone restarts the 48 hours.

The app only needs to call the engine with some origin when it returns to the foreground.

## Case 4: two moments at once

The review dialog is open. Another milestone happens, for example a long session ends.
The second one is counted but does not open a second dialog. It is marked pending and offered later, if the policy allows.

## Case 5: the user rates from Settings

When the app opens the Play Store for a rating, it calls:

```kotlin
markAppAsRatedUseCase(MarkAppAsRatedUseCase.Params)
```

The review is never asked again for this user. The share prompt can still show.

## Case 6: the review could not start, and you want the Play Store

```kotlin
engagementUseCase(EngagementUseCase.Params("alarm_dismissed")).onSuccess { result ->
    if (result == EngagementResult.ReviewUnavailable) {
        context.startActivity(intentFactory.build(IntentType.PlayStore))
        markAppAsRatedUseCase(MarkAppAsRatedUseCase.Params)
    }
}
```

This is optional. If you do nothing, the engine keeps the prompt pending when it can.

## See also

- [How it works](how-it-works.md)
- [platform-engagement README](../README.md)
