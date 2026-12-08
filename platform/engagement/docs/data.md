# Stored data

This page explains the data of the engagement engine and where it is saved.
Back to the [platform-engagement README](../README.md).

## EngagementData

`ObserveEngagementDataUseCase` gives a `Flow` of `EngagementData`. You can use it, for example, for a "Rate the app" card:

```kotlin
data class EngagementData(
    val counts: Map<String, Int>,  // occurrences per origin
    val review: ReviewState,       // attempts, lastAt, ratedAt (hasRated)
    val share: ShareState,         // declines, lastPromptAt, sharedAt (hasShared)
    val pendingPromptAt: Long?,    // when a prompt was left pending
)
```

All times are epoch milliseconds. `hasRated` and `hasShared` come from `ratedAt` and `sharedAt`, so the data also says when it happened.

## Where it is saved

The module has its own Room database, `platform_engagement.db`. The app does not configure anything.

| Table | Columns |
|---|---|
| `engagement_state` (one row, `id` is always 0) | `review_attempts`, `review_last_at`, `review_rated_at`, `share_declines`, `share_last_prompt_at`, `share_shared_at`, `pending_prompt_at` |
| `engagement_origin_count` | `origin` (key), `occurrences` |

- Each change runs in one transaction (read, change, save). Two calls at the same time cannot overwrite each other.
- Only what changed is written. A call that only adds to a counter updates one row.
- The Room schema files are in `platform/engagement/schemas/`.

Progress saved by old versions (JSON in the `platform_engagement` SharedPreferences) is not moved. Every user starts from zero.

## Backup

To keep the progress when the user changes phone, the app must include `platform_engagement.db` in its Auto Backup rules (`data_extraction_rules.xml` and `backup_rules.xml`).

## See also

- [How it works](how-it-works.md)
- [platform-engagement README](../README.md)
