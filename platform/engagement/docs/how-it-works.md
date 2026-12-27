# How the engine works

This page explains what happens on each call, the rules that stop nagging, and the possible results.
Back to the [platform-engagement README](../README.md).

## What happens on each call

```mermaid
flowchart TD
    A["engagementUseCase(origin)"] --> B["origin counter + 1<br/>(an expired pending is dropped)"]
    B --> C{"Another prompt<br/>on screen?"}
    C -- Yes --> C1{"Milestone and a<br/>policy allows it?"}
    C1 -- Yes --> P1["Mark pending, return None"]
    C1 -- No --> N0["None"]
    C -- No --> D{"Milestone or<br/>pending under 48 h?"}
    D -- No --> N1["None"]
    D -- Yes --> E{"Review<br/>allowed?"}
    E -- Yes --> R["Launch in-app review"]
    R -- "Launched" --> RL["ReviewLaunched"]
    R -- "Could not launch" --> F{"Share<br/>allowed?"}
    F -- Yes --> S
    F -- No --> P2["Mark pending, return ReviewUnavailable"]
    E -- No --> G{"Share<br/>allowed?"}
    G -- Yes --> S["Show the share prompt"]
    G -- No --> H["Drop pending, return None"]
    S -- "Picks an app" --> SC["ShareChosen"]
    S -- "Not now, or closes the sheet" --> SN["ShareNotChosen"]
    S -- "Could not be shown" --> P3["Mark pending, return ShareNotChosen"]
```

- The review has priority over the share prompt. The engine shows only one thing per call.
- The counter always goes up, inside a database transaction.
- Nothing is shown in the first 3 days after install. Milestones in this period are counted but not kept pending.
- A prompt only launches on a resumed activity. An activity in the background counts as none.
- When the share prompt is kept pending because there is no resumed activity, the engine logs `engagement_share_deferred`. See [Analytics events](#analytics-events).

## Rules that prevent nagging

These are the defaults of `EngagementPolicy`. An app can change them, also from Remote Config (`EngagementPolicyProvider`):

| | Review | Share |
|---|---|---|
| Never again when | The user rated (`MarkAppAsRatedUseCase`) | The user picked an app to share with |
| Maximum | 3 launches (`maxReviewAttempts`) | 2 declines (`maxShareDeclines`) |
| Wait between two | 90 days (`reviewCooldown`) | 30 days (`shareCooldown`) |
| Gap after the other prompt | 14 days (`minPromptsGap`) | 14 days (`minPromptsGap`) |

| Global rule | Default |
|---|---|
| Time after install before the first prompt (`minInstallAge`) | 3 days |
| How long a pending prompt is kept (`pendingPromptTtl`) | 48 hours |

The gap means the user sees a prompt at most once every two weeks.

Why is the review not "once and done"? Google Play does not say if the dialog was shown. It has its own quota and can ignore the request. So the engine tries up to 3 times, 90 days apart.

Why does a pending prompt expire? The engine should ask right after a good moment. A milestone from three weeks ago is out of context.

A share decline is "Not now", or accepting the question and then closing the share sheet without picking an app.

## Results

| `EngagementResult` | Meaning |
|---|---|
| `None` | Nothing was shown. It was not a milestone, the policy did not allow it, or another prompt was open. |
| `ReviewLaunched` | The Play review was started. It does not mean the user saw it. |
| `ReviewUnavailable` | The review could not start and nothing was shared. |
| `ShareChosen` | The user picked an app to share with. |
| `ShareNotChosen` | The user declined or closed the share prompt, or it could not be shown. |

## Analytics events

The engine logs this Firebase Analytics event:

| Event | Params | When |
|---|---|---|
| `engagement_share_deferred` | `origin`: the origin of the call | The share prompt could not be shown because the app had no resumed activity (for example, it was in the background), and it was marked as pending. |

It is logged on every call that ends this way, not once per pending prompt, so it does not count the number of deferred prompts.
It is not logged for other reasons the prompt could not be shown, or when a call is deferred because another prompt is on screen.
In this case `InAppShare.launch` does not log `in_app_share_failed`, so a background trigger is not counted as a share failure.
The other share events (`in_app_share_*`) come from `InAppShare`. See [In-app review and share](../../device/docs/in-app-review-and-share.md#analytics-events).

## See also

- [Examples](examples.md)
- [Stored data](data.md)
- [platform-engagement README](../README.md)
