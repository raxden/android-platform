# platform-games

This module connects an app to Google Play Games Services v2: the player session, sign-in, achievements, leaderboards and the Play Games screens.
Back to the [root README](../../README.md).

The app declares its leaderboards and achievements. The library keeps the session of the process, calls the SDK on the main thread and returns every result as an `Answer`. Play Games types stay inside the library.

```kotlin
refreshGamesSessionUseCase(RefreshGamesSessionUseCase.Params) // SignedIn, SignedOut, Unavailable
submitGamesScoreUseCase(SubmitGamesScoreUseCase.Params(AppLeaderboard.TOTAL_XP, score = 1_200))
```

## Main ideas

| Concept | What it is | Example |
|---|---|---|
| Session (`GamesSession`) | The Play Games state of this process: `Unknown`, `Unavailable(reason)`, `SignedOut` or `SignedIn(player)`. Kept in memory, never saved. | `GamesSession.SignedIn(GamesPlayer(...))` |
| Leaderboard (`GamesLeaderboard`) | A board the app declares, usually as an enum: a unique `key`, the string resource of its Play Games id, and its `GamesTimeSpan`. | `TOTAL_XP(key = "total_xp", idRes = R.string.games_leaderboard_total_xp, timeSpan = ALL_TIME)` |
| Achievement key (`GamesAchievementKey`) | The app's name for an achievement. The app maps each key to the string resource of its Play Games id. | `GamesAchievementKey("solved_10")` |
| Activity binder (`GamesActivityBinder`) | Every SDK client is created from an activity, so the app attaches its activity to the library. | `gamesActivityBinder.attach(activity)` |
| Signed-in gate | Achievements, scores, ranks and screens need a `SignedIn` session. Without one they fail with `GamesFailure.NotSignedIn` and do not call the SDK. | `Answer.Failure(GamesFailure.NotSignedIn(...))` |

## Set up

**1. Add the dependencies.** The API uses `Answer` and `SuspendUseCase`, but the library does not export their modules:

```kotlin
implementation(platform(libs.platform.bom))
implementation(libs.platform.games) // com.raxdenstudios:platform-games
implementation(libs.platform.core) // com.raxdenstudios:platform-core
implementation(platform(libs.commons.bom))
implementation(libs.commons.core) // com.raxdenstudios:commons-core
```

**2. Add the Play Games app id.** The `APP_ID` meta-data stays in the app manifest, because each app has its own id:

```xml
<application>
    <meta-data
        android:name="com.google.android.gms.games.APP_ID"
        android:value="@string/games_app_id" />
</application>
```

```xml
<string name="games_app_id" translatable="false">123456789012</string>
```

**3. Declare the leaderboards and achievements.** Keep the Play Games ids (`CgkI…`) in string resources that are not translatable:

```kotlin
enum class AppLeaderboard(
    override val key: String,
    @StringRes override val idRes: Int,
    override val timeSpan: GamesTimeSpan,
) : GamesLeaderboard {

    DAILY_CLASSIC(key = "daily_classic", idRes = R.string.games_leaderboard_daily_classic, timeSpan = GamesTimeSpan.DAILY),
    TOTAL_XP(key = "total_xp", idRes = R.string.games_leaderboard_total_xp, timeSpan = GamesTimeSpan.ALL_TIME),
}

val achievements: Map<GamesAchievementKey, Int> = mapOf(
    GamesAchievementKey("solved_10") to R.string.games_achievement_solved_10,
    GamesAchievementKey("solved_100") to R.string.games_achievement_solved_100,
)
```

Which scores a board accepts (ranges, which variant goes to which board) is app logic. Keep it in the app.

**4. Load the library.** The library needs `DispatcherProvider`. `CoreDILibrary` binds it. An app without `CoreDILibrary` must bind it.

```kotlin
override fun provideLibs(): List<DILibrary> = listOf(
    CoreDILibrary(),
    GamesDILibrary(
        leaderboards = AppLeaderboard.entries,
        achievements = achievements,
    ),
    // ...
)
```

The constructor throws `IllegalArgumentException` if a leaderboard key is repeated. Only the keys are checked, but the use cases accept any `GamesLeaderboard`, so the app must pass the same entries it registered, and keys must be unique across all of them because the rank cache is keyed by `key`.

**5. Attach the activity.** Do it in `onCreate`, before the activity is STARTED, because it registers the launcher of the Play Games screens. For example, in `Application.ActivityLifecycleCallbacks`:

```kotlin
override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
    if (activity is ComponentActivity) gamesActivityBinder.attach(activity)
}
```

- The library has no startup initializer. The app attaches the activity itself.
- The activity is held weakly and released when it is destroyed. A new activity replaces the old one, so the library expects a single-activity app.
- `ObserveGamesActivityAttachedUseCase` says when an activity is attached. A call made without one fails with `Failure.ResourceNotFound`. Send it again when the activity is back.

**6. Refresh the session.** Run it every time the app comes to the foreground. The SDK starts itself and tries an automatic sign-in when the first activity is created. Refresh reads the result:

```kotlin
refreshGamesSessionUseCase(RefreshGamesSessionUseCase.Params)
```

If the automatic sign-in fails, Play Games does not try again. The player signs in with `SignInToGamesUseCase`, for example from a Settings button.

## Kill switch

The library does not read any flag. The app decides:

```kotlin
if (isPlayGamesEnabled) {
    refreshGamesSessionUseCase(RefreshGamesSessionUseCase.Params)
} else {
    disableGamesUseCase(DisableGamesUseCase.Params) // GamesSession.Unavailable(DISABLED)
}
```

After `DisableGamesUseCase`, the session is never `SignedIn`, so scores, achievements and screens fail with `GamesFailure.NotSignedIn` and make no SDK call.
It does not stop the SDK: Play Games starts itself at process start.

## What the calls answer

| Situation | Answer |
|---|---|
| Google Play services is missing or too old | Refresh stores `Unavailable(NO_PLAY_SERVICES)`. Sign-in fails with `GamesFailure.Unavailable`. |
| The SDK fails to start | Refresh stores `Unavailable(ERROR)`. |
| The sign-in check fails | Refresh stores `SignedOut`. |
| No refresh has run yet | Sign-in fails with `GamesFailure.Unavailable`. |
| No signed-in player | Scores, ranks, achievements and screens fail with `GamesFailure.NotSignedIn`. |
| No attached (or resumed, for sign-in and screens) activity | `Failure.ResourceNotFound`. |
| The player signs out from a Play Games screen | The session becomes `SignedOut`. |
| One achievement fails to unlock | It is listed in `GamesAchievementsSync.failed`. The call still succeeds. |
| An achievement key has no id | Logged with Timber as an error and skipped. |

The daily rank (`GetGamesLeaderboardRankUseCase`) is kept in memory for 5 minutes per player and board, and read again after a score is sent to that board.

## Public API

| Type | What it does |
|---|---|
| `GamesDILibrary(leaderboards, achievements)` | Koin library. It binds every use case and `GamesActivityBinder`. |
| `GamesActivityBinder` | `attach(activity: ComponentActivity)`, called from the app. |
| `GamesLeaderboard`, `GamesTimeSpan` | Interface for the app's boards, and the view a board opens on (`DAILY`, `ALL_TIME`). |
| `GamesAchievementKey`, `GamesAchievementsSync` | Achievement key, and the result of sending achievements (`unlocked`, `failed`). |
| `GamesSession`, `GamesPlayer`, `GamesPlayerId` | Session of the process and the signed-in player. |
| `GamesLeaderboardRank` | Daily rank, score count and `topPercent`. |
| `GamesFailure` | `NotSignedIn` and `Unavailable`. |
| `ObserveGamesSessionUseCase` | Emits the session now and on every change. |
| `RefreshGamesSessionUseCase` | Checks Play Games and reads the sign-in result. |
| `DisableGamesUseCase` | Stores `Unavailable(DISABLED)`. |
| `SignInToGamesUseCase` | Starts the interactive sign-in. |
| `ObserveGamesActivityAttachedUseCase` | Emits whether an activity is attached. |
| `ShowGamesAchievementsUseCase` | Opens the achievements screen and waits until it is closed. |
| `ShowGamesLeaderboardsUseCase` | Opens the screen with every board. |
| `ShowGamesLeaderboardUseCase` | Opens one board on its `timeSpan` view. |
| `SubmitGamesScoreUseCase` | Sends a score and waits for the server. |
| `GetGamesLeaderboardRankUseCase` | Reads the player's rank on the public daily view. |
| `ReconcileGamesAchievementsUseCase` | Reads the server and unlocks only the achievements still locked. Run it after each sign-in. |
| `UnlockGamesAchievementsUseCase` | Unlocks achievements without reading the server first. |

## Tests in apps

The library has no test artifact. Use mockk in tests:

```kotlin
private val submitGamesScoreUseCase: SubmitGamesScoreUseCase = mockk()

coEvery {
    submitGamesScoreUseCase(SubmitGamesScoreUseCase.Params(AppLeaderboard.TOTAL_XP, 1_200))
} returns Answer.Success(Unit)
```

`GamesPlayer.mock` is a ready-made player for unit tests in apps. It is public on purpose, so an app does not need to build its own.

## See also

- [platform-core](../core/README.md): `Answer`, `CoreDILibrary`, `DIInitializer`.
- [platform-featureflag](../featureflag/README.md): a remote flag for the kill switch.
- [Root README](../../README.md)
