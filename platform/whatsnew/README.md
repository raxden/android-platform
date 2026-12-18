# platform-whatsnew

This module shows a "What's new" bottom sheet once, after the app is updated to a version with news.
The app writes the news of each version in a catalog. The module decides when to show them, draws the sheet over the activity on screen, and remembers that the user saw them. Back to the [root README](../../README.md).

```kotlin
launchWhatsNewUseCase(LaunchWhatsNewUseCase.Params)
```

The sheet has a title ("What's new"), the version ("Version 1.16"), 1 to 4 news items (an icon, a title and a short text) and a "Got it" button.
It takes the colours and the dark mode of the app from the `ThemeProvider` in Koin.

## Set up

**1. Add the dependency.** It comes with the BOM:

```kotlin
implementation(platform(libs.platform.bom))
implementation(libs.platform.whatsnew) // com.raxdenstudios:platform-whatsnew
implementation(libs.platform.core) // com.raxdenstudios:platform-core
```

The module depends only on `platform-core` and `platform-ui`. It does not need `platform-featureflag`.

**2. Register the library** with the catalog of the app:

```kotlin
override fun provideLibs(): List<DILibrary> = listOf(
    CoreDILibrary(),
    UIDILibrary(),
    WhatsNewDILibrary(catalog = AppWhatsNewCatalog),
    // ...
)
```

- The app must bind `SharedPreferences` in Koin: the library saves the last seen version there. Loading `UIDILibrary` is optional: the sheet uses the `ThemeProvider` of Koin (the app's own one, or the default one of `UIDILibrary`), and `DefaultThemeProvider` when there is none. `UIDILibrary` comes from `platform-ui`, so an app that loads it adds that dependency itself.
- The constructor checks the catalog and throws `IllegalArgumentException` when an entry has a version that is not `x.y.z` (such as `"1.16"` or `"v1.16.0"`), a version used twice, or not 1 to 4 items. The message names the entry, so a wrong catalog fails on the first start.
- `isEnabled` turns the sheet off. See [Remote Config](#remote-config).
- **An app with more than one activity** can choose which ones the sheet may cover, like in `ConsentDILibrary`. By default it covers the one on screen, even an alarm that rings. With `canShowOver` it waits for an activity that returns `true`. If none ever does, the sheet never appears and the use case does not return:

  ```kotlin
  WhatsNewDILibrary(
      catalog = AppWhatsNewCatalog,
      canShowOver = { activity -> activity is MainActivity },
  )
  ```

**3. Start it with the app.** Add `WhatsNewInitializer` to the androidx.startup provider of the app manifest, next to the other platform initializers:

```xml
<meta-data
    android:name="com.raxdenstudios.platform.whatsnew.initializer.WhatsNewInitializer"
    android:value="androidx.startup" />
```

It tells the module which activity is on screen. Without it, `LaunchWhatsNewUseCase` returns `Answer.Failure` at once and shows nothing.

**4. Launch it from the ViewModel of the first screen,** after the questions that must come first, such as the data consent:

```kotlin
private fun openApp() = safeLaunch {
    requestConsentUseCase(RequestConsentUseCase.Params)
    launchWhatsNewUseCase(LaunchWhatsNewUseCase.Params).onSuccess { result ->
        if (result.isShown) skipOtherPrompts()
    }
}
```

- If there is nothing to show, it returns at once. If not, it shows the sheet and returns when the user closes it.
- It can be called from the `init` of a ViewModel and from any dispatcher: it waits for an activity.
- `WhatsNewResult.isShown` is `true` when the sheet was shown and closed. Use it to skip other prompts (a rating, a hint) in the same session. `WhatsNewResult.version` is the version of the news shown, such as `"1.16.0"`.
- On `Answer.Failure` the versions could not be read or saved, or the sheet could not be shown. Nothing is saved, so the module tries again on the next start. Open the app all the same.
- Two calls at the same time (a ViewModel created again, or two screens) show one sheet. The second call waits for the first, then finds nothing to show.
- Call it only on a normal launch (launcher icon or recents). When the app is opened from a notification or a deep link, do not call it: nothing is saved, so the sheet appears on the next normal launch.
- To close other prompts **before** the sheet appears, call `GetPendingWhatsNewUseCase` first. It returns the release that will be shown, or `null`. It shows nothing. When it returns `null`, it has already saved the installed version as seen.

**5. Write the catalog:** one entry for each version that has news.

```kotlin
object AppWhatsNewCatalog : WhatsNewCatalog {
    override val releases = listOf(
        WhatsNewRelease(
            version = "1.16.0",
            items = listOf(
                WhatsNewItem(
                    icon = R.drawable.ic_alarm,
                    title = R.string.whatsnew_1_16_alarm_title,
                    body = R.string.whatsnew_1_16_alarm_body,
                ),
                WhatsNewItem(
                    icon = R.drawable.ic_mic,
                    title = R.string.whatsnew_1_16_podcasts_title,
                    body = R.string.whatsnew_1_16_podcasts_body,
                ),
            ),
        ),
    )
}
```

- `version` is the `versionName` of the release, written as `x.y.z` with no suffix.
- 1 to 4 items per release, shown in this order. The order of the releases does not matter.
- Icons and texts are resources of the app, so they follow the language of the device. Use a prefix with the version in the keys (`whatsnew_1_16_...`) and translate them to every language of the app.
- Keep only the last few entries (3 is enough). Delete older entries and their strings.

### What happens if a step is missing

| Missing step | Effect |
|---|---|
| `WhatsNewDILibrary` | The app cannot inject `LaunchWhatsNewUseCase`, and `WhatsNewInitializer` fails on start. |
| `WhatsNewInitializer` | `LaunchWhatsNewUseCase` returns `Answer.Failure` and shows nothing. Nothing is saved. |
| `LaunchWhatsNewUseCase` | The sheet never appears. |
| An entry in the catalog | Nothing is shown for that version. The version is saved as seen. |

## When it shows

The module saves the last version whose news the user saw in `SharedPreferences`, with the key `whatsnew_last_seen_version` (a `versionName` such as `"1.16.0"`).
Versions are compared as three numbers (`major.minor.patch`), so `1.10.0` is newer than `1.9.9`. A suffix after the third number (`-debug`, `-beta`) is ignored.

| Case | Shown | Saved |
|---|---|---|
| Fresh install (nothing saved, and the app was never updated) | Nothing | The installed version, at once |
| Update from a version without this module (nothing saved) | The newest entry that is not newer than the installed version | The installed version, when the sheet is closed |
| Update, with entries newer than the saved version and not newer than the installed one | **Only the newest** of those entries. For example, from 1.15.0 to 1.16.1 with an entry only for 1.16.0, it shows 1.16.0 | The installed version, when the sheet is closed |
| Update with no entry in that range (for example 1.16.0 to 1.16.1 with no 1.16.1 entry) | Nothing | The installed version, at once |
| Same version as the saved one | Nothing | Nothing changes |
| The switch is off (`isEnabled` answers `false`) | Nothing | The installed version, at once. The news are not shown later, even if the switch is turned on again |
| `isEnabled` throws, or a version cannot be read | Nothing (`Answer.Failure`) | Nothing. It tries again on the next start |

- A fresh install is an app whose first install time is the same as its last update time.
- The version is saved when the sheet is **closed** (button, swipe down, tap outside, or back), never when it is shown.
- After a rotation, the sheet is shown again on the new activity. Nothing is saved until it is closed.
- If the process is killed while the sheet is open, it appears again on the next start.
- The saved version is always the **installed** version, not the version of the entry. So, after the sheet of 1.16.0 is closed on 1.16.1, the user never sees 1.16.0 again.
- `isEnabled` is read only when there is an entry to show.

## Remote Config

The module has no Remote Config parameter of its own, and does not depend on `platform-featureflag`.
`WhatsNewDILibrary` takes `isEnabled: suspend () -> Boolean`, which is `{ true }` by default. An app without Remote Config keeps the default.

An app with Remote Config can declare its own switch. In `platform-featureflag` a Boolean parameter is a `FeatureFlag`, so add an entry to the flag enum of the app, with the default `true`:

```kotlin
enum class AppFeatureFlag(
    override val key: String,
    override val defaultValue: Boolean,
) : FeatureFlag {

    // ...
    WHATS_NEW(key = "whatsnew_enabled", defaultValue = true),
}
```

Then pass a lambda that reads it. The lambda runs later, when Koin is ready, so it can get the use case from Koin:

```kotlin
override fun provideLibs(): List<DILibrary> = listOf(
    CoreDILibrary(),
    UIDILibrary(),
    FeatureFlagDILibrary(
        flags = AppFeatureFlag.entries,
        minimumFetchInterval = if (BuildConfig.DEBUG) Duration.ZERO else 1.hours,
    ),
    WhatsNewDILibrary(
        catalog = AppWhatsNewCatalog,
        isEnabled = {
            GlobalContext.get().get<IsFeatureFlagEnabledUseCase>()(
                IsFeatureFlagEnabledUseCase.Params(AppFeatureFlag.WHATS_NEW),
            ).getValueOrDefault(AppFeatureFlag.WHATS_NEW.defaultValue)
        },
    ),
    // ...
)
```

| Key | Type | Default | Effect |
|---|---|---|---|
| `whatsnew_enabled` | Boolean | `true` | `false` turns the sheet off. It can only turn it off: with no entry in the catalog nothing is shown anyway. |

- With `false`, the installed version is saved as seen, so those news are never shown, even after the switch is turned on again. Only news of a later version can appear.
- `IsFeatureFlagEnabledUseCase` can wait up to 2 seconds for the first fetch of the process. Then it answers the last active value or the default.
- Create the parameter in the Firebase console only when you need to turn the sheet off.

## Events

| Event | Parameters | When |
|---|---|---|
| `whatsnew_shown` | `version` | The sheet is on screen. Once per launch: it is not sent again after a rotation. |
| `whatsnew_closed` | `version`, `method`: `button`, `swipe` or `back` | The user closes the sheet. |

- `version` is the version of the news shown (such as `"1.16.0"`), not the installed version.
- `swipe` also covers a tap outside the sheet.
- The library gets `FirebaseAnalytics` itself. It does not bind it in Koin, so it never clashes with a binding of the app.
- Events follow the data consent of the app: when usage statistics are off, Firebase does not send them.

## Texts

The module has its texts in `ca-rES`, `de`, `en`, `es`, `fr`, `in`, `it`, `nl`, `pl`, `pt`, `pt-rPT`, `ru` and `tr`. The default `values/` is English.

| Key | English | Where |
|---|---|---|
| `whatsnew_title` | What's new | Title of the sheet |
| `whatsnew_subtitle` | Version %1$s | Below the title. `%1$s` is the version as `major.minor`, such as `1.16` |
| `whatsnew_close` | Got it | The button |

- **Change a text:** declare the same key in `strings.xml` of the app, in every language of the app.
- **Languages:** an app with fewer languages must set `localeFilters`. If not, a phone in Polish shows the sheet in Polish and the rest of the app in its default language.
- The texts of the news belong to the app (see step 5).

## Known limits

- **`DownloadedUpdatePrompt` of `platform-device` does not wait for the sheet.** When a flexible in-app update is ready, its prompt starts on its own and can appear while the sheet is open. A required update (`RequiredUpdatePrompt`) must be handled by the app: do not call the use case in that session.
- **Back has no predictive animation.** The sheet uses its own back handler to tell back from a swipe, so the shrink animation of the predictive back gesture is lost. Back still hides the sheet with the normal animation.
- **A tap outside the sheet counts as `swipe`.** Material 3 sends both to the same callback.
- **A downgrade lowers the saved version.** If the installed version is older than the saved one (only possible with a sideloaded APK), the installed version is saved. After the next update, the news of that range can appear again.
- **A process opened by a notification counts as a launch** if the app calls the use case there. The module does not know the launch source: the app decides (see step 4).

## Public API

| Type | What it does |
|---|---|
| `WhatsNewDILibrary(catalog, isEnabled = { true }, canShowOver = { true })` | Koin library. Checks the catalog. |
| `WhatsNewInitializer` | androidx.startup initializer. Tracks the activity on screen. |
| `LaunchWhatsNewUseCase` | Decides, shows the sheet and waits until it is closed. Returns at once when there is nothing to show. |
| `GetPendingWhatsNewUseCase` | The release to show now, or `null` (then the installed version is already saved). Shows nothing. |
| `WhatsNewResult(isShown, version)` | Whether the sheet was shown, and the version of its news. |
| `WhatsNewCatalog` | Implemented by the app: `releases`. |
| `WhatsNewRelease(version, items)` | The news of one version. 1 to 4 items. |
| `WhatsNewItem(icon, title, body)` | One piece of news: a drawable and two string resources. |

## How to test it on a device

The module only shows the sheet after an **update**. A fresh install never shows it.

1. Install a build of a version **without** an entry in the catalog (or the version before), and open it once. It saves that version.
2. Raise `versionName` to a version with an entry, and install it over the old one:

   ```bash
   adb install -r app-debug.apk
   ```

   `adb install -r` keeps `firstInstallTime` and changes `lastUpdateTime`, so the module sees an update, not a fresh install. Do not uninstall first: that is a fresh install.
3. Open the app normally. The sheet appears after the consent question. Check the button, a swipe down, a tap outside and back. Each one closes it, and it does not appear again on the next start.
4. Rotate the phone while the sheet is open: it appears again, and nothing is saved until it is closed.

To see the sheet again without a new build, clear the saved version. It lives in the `SharedPreferences` file the app binds in Koin (`<file>` below):

```bash
adb shell run-as <package> cat shared_prefs/<file>.xml   # find whatsnew_last_seen_version
adb shell run-as <package> sed -i '/whatsnew_last_seen_version/d' shared_prefs/<file>.xml
adb shell am force-stop <package>
```

With no saved value and an app that was updated at least once, the sheet appears on the next start. A debug suffix in `versionName` (`1.16.0-debug`) is fine: it is ignored.

In UI tests, use the test tags `whatsnew_sheet`, `whatsnew_item` and `whatsnew_close`.

## Tests

The screenshot tests compare the sheet content with the images in `src/test/snapshots`:

```bash
./gradlew :platform:whatsnew:verifyRoborazziDebug   # fails when an image changes
./gradlew :platform:whatsnew:recordRoborazziDebug   # saves the new images
```

CI does not run them. Run them after a change in a text or in the sheet.

## See also

- [platform-consent](../consent/README.md): the data consent question, shown before the sheet.
- [platform-featureflag](../featureflag/README.md): Remote Config.
- [platform-core](../core/README.md): `Answer`, `CoreDILibrary`, `DIInitializer`.
- [Root README](../../README.md)
