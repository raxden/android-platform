# platform-ui

Jetpack Compose building blocks for the apps: the app theme, ready-made components, base classes for screens, and navigation helpers.
Back to the [root README](../../README.md).

## What is inside

| Area | Main classes | Page |
|---|---|---|
| Theme | `Theme`, `ThemeProvider`, `ThemeManager`, `ThemeSource`, `ThemeDelegate` | [Theme](docs/theme.md) |
| Screens | `FeatureScreen`, `Component`, `ScreenState`, `LayoutProvider`, `ContentProvider`, `Navigator` | [Screens and navigation](docs/screens.md) |
| Components | `Button`, `TopBar`, `IconButton`, `Dialog`, `BottomSheet`, `Item`, `Label`, `Skeleton`, ... | [Components](docs/components.md) |
| Modals from code | `ActivityModalHost` | Shows a composable over an activity and waits for its answer. See its KDoc. |
| Motion and haptics | `pressScale`, `appearShine`, `rememberReducedMotion`, `AppHaptics` | [Motion and haptics](docs/motion-and-haptics.md) |
| Mappers and models | `ErrorModel`, `ErrorModelDataMapper`, `DurationModelMapper`, `DateDataMapper` | below |

## Set up

Add `UIDILibrary()` to `provideLibs()`:

```kotlin
override fun provideLibs(): List<DILibrary> = listOf(
    CoreDILibrary(),
    UIDILibrary(),
    // ...
)
```

`UIDIModule` binds these types:

| Type | Implementation |
|---|---|
| `StringProvider`, `IntentFactory` | From commons-android. |
| `ThemeProvider` | `DefaultThemeProvider` (singleton). Override it with your own color schemes. |
| `ThemeManager` | `ThemeManagerImpl`. |
| `ThemeDelegate` | `ThemeDelegateImpl`. It needs a `ThemeSource` bound by the app. |
| `DateDataMapper`, `DurationModelMapper`, `ErrorModelDataMapper` | The default implementations. |

## Mappers and models

| Class | What it does |
|---|---|
| `ErrorModel(title, message)` | Immutable error text for the UI. |
| `ErrorModelDataMapper.toErrorModel(failure)` | Maps a `Failure` to an `ErrorModel`. It uses the `error_*` strings of this module. For `Network.Client` and `Network.Server` the message is the failure message. For `Network.Connection` it says there is no internet. Other failures give a generic message. |
| `DurationModelMapper.transform(duration)` | Text like "2 hours 5 minutes". It returns an empty string for less than 2 minutes. |
| `DateDataMapper.toHourMinutes(localDateTime)` | The hour and minutes as text. |

Texts are in `values/strings.xml`. They are translated to `ca-rES`, `de`, `en`, `es`, `fr`, `it`, `nl`, `pt` and `ru`.

## See also

- [platform-core](../core/README.md): `Failure`, `DIInitializer`.
- [Root README](../../README.md)
