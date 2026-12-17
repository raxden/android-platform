# platform-featureflag

This module turns app features on or off from the server, and tunes numbers and texts, and runs A/B tests, without a new release.
It uses Firebase Remote Config. Back to the [root README](../../README.md).

The app declares its flags and parameters. The library sets their defaults, fetches the remote values once per process, and answers reads. A read never fails.

```kotlin
isFeatureFlagEnabledUseCase(IsFeatureFlagEnabledUseCase.Params(AppFeatureFlag.PODCASTS))
getRemoteParamUseCase(GetRemoteParamUseCase.Params(EconomyParam.COINS_PER_PUZZLE))
```

## Main ideas

| Concept | What it is | Example |
|---|---|---|
| Flag (`FeatureFlag`) | A boolean Remote Config parameter with a `key` and a `defaultValue`. The app declares it, usually as an enum. | `PODCASTS(key = "podcasts_enabled", defaultValue = false)` |
| Param (`RemoteParam<T>`) | A typed parameter: `LongRemoteParam`, `DoubleRemoteParam` or `StringRemoteParam`. | `COINS_PER_PUZZLE(key = "sb_coins_per_puzzle", defaultValue = 5)` |
| Experiment (`Experiment<V>`) | An A/B test: one text parameter with a different value per group. It has no default value. See [Experiments](#experiments). | `exp_button_color` with `control` and `green` |
| Fetch (`FetchFeatureFlagsUseCase`) | Sets the defaults, fetches the remote values and activates them. Once per process. | Run by `FeatureFlagInitializer` |
| Read | `IsFeatureFlagEnabledUseCase`, `GetRemoteParamUseCase` and `GetExperimentVariantUseCase`. They always succeed. On any error they answer the default (`NotAssigned` for an experiment). | `Answer.Success(true)` |
| Minimum fetch interval | How long fetched values stay cached. The app sets it. | 0 in debug, 1 hour in release |

## Set up

The app needs Firebase (`google-services.json` and the Google Services plugin).

**1. Add the dependencies.** The API uses `Answer` and `SuspendUseCase`, but the library does not export their modules. So the app also needs platform-core and commons-core:

```kotlin
implementation(platform(libs.platform.bom))
implementation(libs.platform.featureflag) // com.raxdenstudios:platform-featureflag
implementation(libs.platform.core) // com.raxdenstudios:platform-core
implementation(platform(libs.commons.bom))
implementation(libs.commons.core) // com.raxdenstudios:commons-core
```

**2. Declare the flags.** Keys must be unique and match the console:

```kotlin
enum class AppFeatureFlag(
    override val key: String,
    override val defaultValue: Boolean,
) : FeatureFlag {

    PODCASTS(key = "podcasts_enabled", defaultValue = false),
}
```

Params are optional. Use one enum per type. A param key must not repeat and must not equal a flag key:

```kotlin
enum class EconomyParam(
    override val key: String,
    override val defaultValue: Long,
) : LongRemoteParam {

    COINS_PER_PUZZLE(key = "sb_coins_per_puzzle", defaultValue = 5),
    PROTECTOR_PRICE(key = "sb_protector_price", defaultValue = 200),
}
```

**3. Register the library.** Pass the debug flag of the app, not of the library: the library `BuildConfig.DEBUG` is always false.

```kotlin
override fun provideLibs(): List<DILibrary> = listOf(
    FeatureFlagDILibrary(
        flags = AppFeatureFlag.entries,
        minimumFetchInterval = if (BuildConfig.DEBUG) Duration.ZERO else 1.hours,
        params = EconomyParam.entries, // optional, default is emptyList()
        experiments = listOf(ButtonColorExperiment), // optional, default is emptyList()
    ),
    // ...
)
```

The constructor throws `IllegalArgumentException` if the interval is negative, if a param key is repeated, or if a param key equals a flag key.
It also throws if an experiment key is repeated or equals a flag or param key, or if an experiment has a blank or repeated variant value.
The interval is cut to whole seconds. With a zero interval in debug, a console change shows on the next launch.

**4. Fetch at app start.** Add `FeatureFlagInitializer` to the androidx.startup provider. The app does not write its own initializer:

```xml
<provider
    android:name="androidx.startup.InitializationProvider"
    android:authorities="${applicationId}.androidx-startup"
    android:exported="false"
    tools:node="merge">
    <meta-data
        android:name="com.raxdenstudios.platform.featureflag.initializer.FeatureFlagInitializer"
        android:value="androidx.startup" />
</provider>
```

`FeatureFlagInitializer` runs `FetchFeatureFlagsUseCase` on `CoroutineScopeProvider.io`. A failure only writes a Timber warning.

- It depends on `DIInitializer`, so Koin starts first. The `Application` must implement `DIAppProvider`. See [Starting DI](../core/docs/starting-di.md).
- It gets `CoroutineScopeProvider` from Koin. `CoreDILibrary` binds it. An app without `CoreDILibrary` must bind it.
- It does not depend on `TimberInitializer`, because this module does not use platform-device. The warning comes after a network call, so the Timber tree is normally ready.
- It is opt-in. If the app has its own copy, delete it. Two entries would fetch twice per process.

**5. Read the values:**

```kotlin
val enabled = isFeatureFlagEnabledUseCase(
    IsFeatureFlagEnabledUseCase.Params(AppFeatureFlag.PODCASTS),
).getValueOrDefault(AppFeatureFlag.PODCASTS.defaultValue)

val coins: Long = getRemoteParamUseCase(
    GetRemoteParamUseCase.Params(EconomyParam.COINS_PER_PUZZLE),
).getValueOrDefault(EconomyParam.COINS_PER_PUZZLE.defaultValue)
```

`GetRemoteParamUseCase` is not a `SuspendUseCase`. Its `invoke` is generic, so the result type follows the param (`Long`, `Double` or `String`).

## What a read answers

This table is for flags and params. Experiments have [their own](#what-the-app-does-with-the-answer).

| Situation | Answer |
|---|---|
| A remote value was activated (now or in an earlier process) | The remote value. |
| The key is known but no remote value was fetched | The in-app default (`defaultValue`). |
| The key has no in-app default (for example a param not passed to `FeatureFlagDILibrary`) | `defaultValue`. |
| Reading throws (for example `"abc"` for a `LongRemoteParam`) | `defaultValue`. |

The library does not check ranges. If a value has bounds (prices, rewards), the app clamps it and uses the default when it is out of range.

**First fetch.** A screen can read before the first fetch ends.

- A read waits for the first activation, at most 2 seconds from that read.
- After one read has timed out, or the activation has finished, no later read waits in that process.

**Fetch details.** Each of the three steps (set defaults, apply settings, fetch) has a 10 second timeout, so a full fetch can take about 30 seconds. This never delays reads by more than 2 seconds.
If the fetch fails (offline, timeout, Firebase error), it returns `Answer.Failure`. This is not fatal: reads use the last active values or the defaults, and the next process start fetches again.

## Add a flag or a param

Flag:

1. Add an entry to the app enum with a unique key. The default should keep the feature off.
2. Create the boolean parameter in the Firebase console with the same key.
3. Read it with `IsFeatureFlagEnabledUseCase`.

Param:

1. Add an entry to the enum of the right type, with a unique key and the value the app uses today as default.
2. Make sure the enum is in `params` of `FeatureFlagDILibrary`.
3. Create the parameter in the console with the same key. Use type Number for `Long` and `Double`, and String for `String`.
4. Read it with `GetRemoteParamUseCase`. Clamp it if it has a valid range.

## Experiments

An experiment is an A/B test made with Firebase A/B Testing. Each group gets a different text in one Remote Config parameter.
You can stop the test, or give the winner to everyone, from the Firebase console. No new app version is needed.

The library only reads the group. It sends no analytics and stores nothing on the device. Firebase keeps the same group for each installation, and the app sends its own exposure event.

### Declare

One enum for the groups and one object for the test. `value` is the exact text set in the console:

```kotlin
enum class ButtonColorVariant(
    override val value: String,
) : ExperimentVariant {

    CONTROL(value = "control"),
    GREEN(value = "green"),
}

data object ButtonColorExperiment : Experiment<ButtonColorVariant> {
    override val key: String = "exp_button_color"
    override val variants: List<ButtonColorVariant> = ButtonColorVariant.entries
}
```

Add it to `experiments` of `FeatureFlagDILibrary`. The library checks the keys and values there. It never registers an in-app default for an experiment.

### Read

```kotlin
val assignment = getExperimentVariantUseCase(
    GetExperimentVariantUseCase.Params(ButtonColorExperiment),
).getValueOrDefault(ExperimentAssignment.NotAssigned)

when (assignment) {
    is ExperimentAssignment.Assigned -> {
        show(assignment.variant)
        tracker.buttonColorExposed(assignment.variant) // the app's own event
    }
    ExperimentAssignment.NotAssigned -> show(ButtonColorVariant.CONTROL) // no event
}
```

Read once per screen and keep the result. The first fetch can end after the 2 second wait, so a later read can answer a group when the first one answered `NotAssigned`.

### What the app does with the answer

| Situation | Answer | The app |
|---|---|---|
| A remote value was activated (now or in an earlier process) and it matches a variant | `Assigned(variant)` | Shows the variant and sends the exposure event. |
| No remote value: first launch offline, fetch too slow, or no value for this user in the console | `NotAssigned` | Shows its control. Sends no event. |
| The remote text is blank or matches no variant (upper and lower case matter) | `NotAssigned` | Shows its control. Sends no event. |

`NotAssigned` is not the control group. These users are out of the test. If the app sends the exposure event for them, the results are wrong.

**Exposure event.** The app sends it with its own tracker when the user sees the variant, not when the app starts. Use the same event name for all the groups.

### Create the experiment in the console

1. Publish an app version that has the experiment and its exposure event.
2. Open Remote Config and create a String parameter with the experiment `key`. Set its default value to **Use in-app default**. Then users out of the test get no remote value, so they are `NotAssigned`. With a text like `control` as the default value, they would look like a group.
3. Open A/B Testing and create a Remote Config experiment.
4. Targeting: choose the app and the first version that has the experiment. To check a group on a test device, use its Firebase installation ID.
5. Exposure: choose the percentage of users. The console starts with a low value (5 %), so check it.
6. Activation event: choose the app's exposure event, so only users who saw the test count in the results. It cannot also be the goal.
7. Goals: choose the metric to improve.
8. Variants: choose the parameter and give one `value` to each group. **Baseline** starts as *(no change)*: change it to the control text (for example `control`). If you leave *(no change)*, its users get no remote value, so they are `NotAssigned` and the test has no control group.
9. Save, then select **Publish changes** to start the experiment. *Save* alone keeps it only in that browser tab.

### Stop it or roll out the winner

- **Stop:** stop the experiment in A/B Testing. Users go back to the parameter value. With *Use in-app default* they are `NotAssigned`, so they see the control.
- **Roll out the winner:** choose **Roll out variant** in the experiment, then review and publish the change in Remote Config. The users that match the targeting of the test get `Assigned(winner)`. To give it to everyone, set the winner text as the default value of the parameter.

Each device sees the change after its next fetch, normally at the next app start, when the minimum fetch interval has passed.
When the test is over, make the winner the normal code in a later version and delete the experiment. Keep the parameter in the console while old app versions still read it.

## Tests in apps

The library has no test artifact. Use mockk in tests:

```kotlin
private val getRemoteParamUseCase: GetRemoteParamUseCase = mockk()

coEvery {
    getRemoteParamUseCase(GetRemoteParamUseCase.Params(EconomyParam.COINS_PER_PUZZLE))
} returns Answer.Success(7L)

coEvery {
    getExperimentVariantUseCase(GetExperimentVariantUseCase.Params(ButtonColorExperiment))
} returns Answer.Success(ExperimentAssignment.Assigned(ButtonColorVariant.GREEN))
```

## Public API

| Type | What it does |
|---|---|
| `FeatureFlag` | Interface for flags (`key`, `defaultValue`). |
| `RemoteParam<T>` | Sealed base of params. Apps implement `LongRemoteParam`, `DoubleRemoteParam` or `StringRemoteParam`. |
| `Experiment<V>` | Interface for A/B tests (`key`, `variants`). |
| `ExperimentVariant` | Interface for the groups of a test (`value`). |
| `ExperimentAssignment<V>` | Answer of an experiment: `Assigned(variant)` or `NotAssigned`. |
| `FeatureFlagDILibrary(flags, minimumFetchInterval, params = emptyList(), experiments = emptyList())` | Koin library. It binds the four use cases. |
| `FetchFeatureFlagsUseCase` | Fetches and activates the remote values. |
| `IsFeatureFlagEnabledUseCase` | Reads a flag. |
| `GetRemoteParamUseCase` | Reads a param. |
| `GetExperimentVariantUseCase` | Reads the group of an experiment. |
| `FeatureFlagInitializer` | androidx.startup initializer. It fetches once per process. |

Firebase types stay inside the library. `FirebaseRemoteConfig` is not bound in Koin, so it does not clash with an app binding.

## See also

- [platform-core](../core/README.md): `Answer`, `DIInitializer`.
- [Root README](../../README.md)
