# platform-consent

This module asks users if the app may collect usage statistics (Firebase Analytics) and crash reports (Firebase Crashlytics), where the law needs a yes first.
It saves the answer, turns both services on or off, and gives the switches for Settings. Back to the [root README](../../README.md).

Nothing is collected before the user says yes in the region of the law, whatever Remote Config says.

```kotlin
ConsentGate(screenState = screenState) {
    NavHost(...)
}
```

## What the user decides

| Choice | Service | Off means |
|---|---|---|
| Usage statistics | Firebase Analytics | No event leaves the device. Saying no resets the analytics identifier of the installation. |
| Crash reports | Firebase Crashlytics | No report leaves the device. Reports waiting to be sent are deleted. |

The question does not cover other Firebase services, such as Remote Config and Cloud Messaging.
It does not cover ads either. An app with ads in Europe needs its own study.

## Set up

The app needs Firebase (`google-services.json` and the Google Services plugin).

**1. Add the dependency:**

```kotlin
implementation(platform(libs.platform.bom))
implementation(libs.platform.consent) // com.raxdenstudios:platform-consent
implementation(libs.platform.core) // com.raxdenstudios:platform-core
```

**2. Register the library** and its Remote Config parameters:

```kotlin
override fun provideLibs(): List<DILibrary> = listOf(
    CoreDILibrary(),
    UIDILibrary(),
    FeatureFlagDILibrary(
        flags = AppFeatureFlag.entries,
        minimumFetchInterval = if (BuildConfig.DEBUG) Duration.ZERO else 1.hours,
        params = ConsentRemoteParams.all, // add the params of the app with +
    ),
    ConsentDILibrary(
        privacyPolicyUrl = "https://example.com/privacy",
        isCrashReportingAvailable = !BuildConfig.DEBUG,
    ),
    // ...
)
```

- `isCrashReportingAvailable = false` keeps crash reports off for that build, whatever the user says.
- The constructor throws `IllegalArgumentException` if the URL is blank.
- The library takes `SharedPreferences` from Koin. The app must bind it.

**3. Start it with the app.** Add `ConsentInitializer` to the androidx.startup provider of the app manifest, next to `FeatureFlagInitializer`:

```xml
<meta-data
    android:name="com.raxdenstudios.platform.consent.initializer.ConsentInitializer"
    android:value="androidx.startup" />
```

The library manifest sets `firebase_analytics_collection_enabled` and `firebase_crashlytics_collection_enabled` to `false`.
Remove both lines from the app manifest. A different value there breaks the manifest merge.
An initializer of the app that sends events must list `ConsentInitializer` in its `dependencies()`.

**4. Wrap the content of the first activity** with `ConsentGate`, inside the theme of the app. The question takes its colours from `MaterialTheme`.
Use the optional `illustration` parameter to change the picture.

**5. Show the switches in Settings.** The question says that the user can change their mind there, so this step is needed:

```kotlin
ConsentSettingsSection(screenState = screenState)
```

To draw its own rows, an app uses `ObserveConsentStateUseCase` and `SaveConsentUseCase`.

### What happens if a step is missing

| Missing step | Effect |
|---|---|
| Params in `FeatureFlagDILibrary` | The library still works. Values set in the console are read, and the others use the default. |
| `ConsentInitializer` | Nothing is applied at start, and the Remote Config values are never used, so nobody is asked. On a new installation nothing is collected. Where the app already collected, the services go on as they were. |
| `FeatureFlagInitializer` | No new Remote Config value arrives, so nobody is asked on a new installation. |
| `ConsentGate` | Nobody is asked. In the region, collection stays off. |
| `ConsentSettingsSection` | The user cannot change the answer. Do not publish the app like this. |

## Remote Config

Create these parameters in the Firebase console. Only `consent_screen_enabled` is needed: without it nobody is asked.

| Key | Type | Default | Effect |
|---|---|---|---|
| `consent_screen_enabled` | Boolean | `false` | **Must be `true` for the question to appear.** With `false` it never appears, whatever the other parameters say. The same as `consent_mode = off`. |
| `consent_mode` | String | `region` | `region`: ask where the law says. `everyone`: ask in every country. `off`: ask nobody. |
| `consent_extra_countries` | String, such as `BR,CA` | empty | Adds countries to the region. It can never remove one. |
| `consent_version` | Number | `1` | When it goes up, everyone with an older answer is asked again. |
| `consent_show_on_launch` | Number | `1` | The question appears on this launch of the app, or on the first one after it while there is no answer. |
| `consent_choose_separately` | Boolean | `true` | `false`: the question has no "Choose separately" and no switches, only "No, thanks" and "Accept". |
| `consent_analytics_default` | Boolean | `true` | How the usage statistics switch starts in "Choose separately". |
| `consent_crash_reports_default` | Boolean | `true` | How the crash reports switch starts in "Choose separately". |

What happens with a user who has not answered:

| Mode | In the region | Outside |
|---|---|---|
| `region` | Asked. Collection off until the answer. | Not asked. Collection on. |
| `everyone` | Asked. Collection off until the answer. | Asked. Collection off until the answer. |
| `off` | Not asked. **Collection stays off.** | Not asked. Collection on. |

- A saved answer always wins over the mode.
- After `consent_version` goes up, an older answer does not count. Collection is off until the new answer, also outside the region. With `off` nobody is asked: outside the region the library keeps the old answer, and in the region collection is off.
- A Boolean parameter only understands `true` and `false`. Any other value, such as `0` or `no`, counts as its default.
- An unknown mode counts as `region`. Unknown countries are ignored. A version or a launch below 1 counts as 1.
- **Values are used from the next start.** The library saves the values it receives and the start reads only the saved ones, so it never waits for the network. The very first start has no saved value and asks nobody. If the fetch takes more than two seconds, the values can need one more start.

### Turn the question on or off

The question appears only with `consent_screen_enabled = true`. With `false` nobody is asked, whatever `consent_mode`, `consent_version` and `consent_show_on_launch` say.

- In the region collection stays off for whoever has not said yes, and outside it is on. The switches of Settings still work.
- **The first launch of a fresh installation never asks.** No Remote Config value is saved yet, so it uses `false`. With `true` in the console, the question appears from the second launch. Until then nothing is collected in the region.

### Ask on a later launch

With `consent_show_on_launch = 3`, whoever has to be asked is not asked on launches 1 and 2.

- **Nothing is collected while the question waits.** In the region, the first launches are not measured. Where nobody is asked, nothing changes.
- **A fresh installation is never asked on launch 1**, as no Remote Config value is saved yet. So `1` and `2` do the same there.
- A launch is a process of the app that opens an activity. Coming back to an app that is still in memory is not a new launch. A process started by a notification, an alarm or a worker does not count.
- The count starts with the first version of the app that has this module, also for users who update.
- It also applies to a new question after `consent_version` goes up, but the count does not start again.
- `ConsentState.isPending` is `false` while the question waits. The switches of Settings work, and using them is an answer.
- If the number of the launch cannot be read, the user is asked.

### How the switches start

Both switches of "Choose separately" start on. Nothing is collected until the user taps "Save my choice".
They are not the switches of Settings, which always show what is collected now.

**In the European Union and the United Kingdom a switch that is already on is not a valid consent** (recital 32 of the GDPR, and the Planet49 ruling, C-673/17).
To start them off, set `consent_analytics_default` and `consent_crash_reports_default` to `false`. This also works for new users, as the question never appears before the Remote Config values are saved.

## Who is in the region

The European Union, Iceland, Liechtenstein, Norway, the United Kingdom and Switzerland, plus `consent_extra_countries`.
Gibraltar (`GI`), Jersey (`JE`), Guernsey (`GG`) and the Isle of Man (`IM`) are not in the list. Add them with the parameter if the app needs it.

| Source of the country | In the region when |
|---|---|
| Mobile network or SIM | The country is in the region. |
| Language (no network and no SIM) | The country of the language **or** of the time zone is in the region, or the time zone has no country (UTC). |
| Not known | Always. |

## Texts

The module has all the texts in `ca-rES`, `de`, `en`, `es`, `fr`, `in`, `it`, `nl`, `pl`, `pt`, `pt-rPT`, `ru` and `tr`.

- **Change a text:** declare the same key in `strings.xml` of the app, in every language of the app.
- **Add a promise of the app**, such as "We don't use them for ads": declare `consent_extra_message`. It is empty in the module, and it shows below the message.
- **Languages:** an app with fewer languages must set `localeFilters`. If not, a phone in Polish shows the question in Polish and the rest of the app in its default language.

These are legal texts. Review them when the app starts to collect other data.

| Key | Where |
|---|---|
| `consent_title`, `consent_message`, `consent_extra_message`, `consent_change_later` | The question |
| `consent_reject`, `consent_accept`, `consent_choose_separately`, `consent_save` | The buttons |
| `consent_analytics`, `consent_crash_reports` and their `_description` | The switches, in the question and in Settings |
| `consent_settings_title` | The header of `ConsentSettingsSection` |
| `consent_privacy_policy`, `consent_open_link_error` | The link, and the error when no app can open it |

## How it works

1. Both services are off in the library manifest.
2. On every process start, `ConsentInitializer` turns each service on or off with the saved answer, or with the mode and the country when there is none. It blocks for a moment, so the first events of the process are not lost. Then it saves the Remote Config values in the background. The first activity of the process counts as a launch.
3. `ConsentGate` draws nothing until the state is known, then the question or the content. While the question is on screen the content is not composed. Closing the app without an answer saves nothing.
4. An answer changes the services first and is saved after. If a service fails, the answer is saved anyway and applied at the next start.

If the state cannot be read, collection stays off and the app opens.
"No, thanks" and "Accept" always have the same size and colour.

| Saved key | What it has |
|---|---|
| `data_collection_consent` | The answer and its version. An answer without a version is of version 1. |
| `consent_policy` | The last Remote Config values. |
| `consent_launch_count` | How many launches the app had. |

## Event

| Event | Parameters | When |
|---|---|---|
| `data_consent_answered` | `analytics`, `crash_reports`: `true` or `false` | The answer to the question is saved. |

The event is only sent when usage statistics are allowed, so nobody can count the users who say no.
The Settings switches send no event.

## Public API

| Type | What it does |
|---|---|
| `ConsentDILibrary(privacyPolicyUrl, isCrashReportingAvailable)` | Koin library. |
| `ConsentInitializer` | androidx.startup initializer. |
| `ConsentRemoteParams` | `all`: the parameters for `FeatureFlagDILibrary`. |
| `ConsentGate` | Draws the question or the content of the app. |
| `ConsentSettingsSection` | Header and two switches for Settings. |
| `ConsentComponent`, `ConsentViewModel` | The question alone, for an app that decides by itself when to show it. |
| `ObserveConsentStateUseCase` | Emits `ConsentState` now and on every change. |
| `SaveConsentUseCase` | Applies and saves a `Consent`. |
| `Consent`, `ConsentState` | What may be collected, and whether the user has to be asked now. |

## Tests

The screenshot tests compare the question with the images in `src/test/snapshots`:

```bash
./gradlew :platform:consent:verifyRoborazziDebug   # fails when an image changes
./gradlew :platform:consent:recordRoborazziDebug   # saves the new images
```

CI does not run them. Run them after a change in a text or in the screen.

In apps, use the test tags `consent_*` (for example `consent_accept` and `consent_reject`) to answer the question.

## See also

- [platform-featureflag](../featureflag/README.md): Remote Config.
- [platform-core](../core/README.md): `Answer`, `CoreDILibrary`, `DIInitializer`.
- [Root README](../../README.md)
