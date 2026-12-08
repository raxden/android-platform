# Theme

This page explains how the app theme works in `platform-ui`: the classes, how to give your colors, and how to follow the user's choice.
Back to the [platform-ui README](../README.md).

## Classes

| Type | What it is |
|---|---|
| `Theme` | `Theme.Device` (follow the system) or `Theme.App(dark)` (the user's choice). |
| `ThemeProvider` | Holds the current `Theme` and applies it with `Apply { ... }`. |
| `ColorSchemeThemeProvider` | A `ThemeProvider` built from one light and one dark `ColorScheme`. |
| `AbstractThemeProvider` | Base class for apps that need their own `getColorScheme(theme)`. |
| `DefaultThemeProvider` | `ColorSchemeThemeProvider` with the Material default schemes. It is bound by `UIDIModule`. |
| `ThemeManager` | `current()` and `update(theme)`. |
| `ThemeSource` | Interface the app implements. It gives a `Flow<Theme>` with the user's choice. |
| `ThemeDelegate` | Collects the `ThemeSource` and calls `ThemeManager.update` on each change. |

`Theme.isDarkTheme()` is a composable. It reads the system setting for `Theme.Device`.

## Use your own colors

Bind a `ColorSchemeThemeProvider` with your schemes. You do not need a subclass:

```kotlin
single<ThemeProvider> {
    ColorSchemeThemeProvider(
        lightColorScheme = lightScheme,
        darkColorScheme = darkScheme,
    )
}
```

Bind it in a module that loads after `UIDILibrary`, so it replaces the default.

`Apply { ... }` wraps the content in `MaterialTheme`. It also sets the status bar and navigation bar icons from the resolved theme.
So the bars match the app choice, even when it differs from the system setting.

## Follow the user's choice

`UIDIModule` binds `ThemeDelegate`. The app binds a `ThemeSource` that maps its saved setting to `Theme`:

```kotlin
factory<ThemeSource> {
    val observeSettingsUseCase: ObserveSettingsUseCase = get()
    ThemeSource {
        observeSettingsUseCase(ObserveSettingsUseCase.Params)
            .mapNotNull { result -> result.getValueOrNull()?.theme?.toTheme() }
    }
}
```

Then call the delegate from a ViewModel that lives as long as the UI:

```kotlin
init {
    themeDelegate.observeTheme(viewModelScope)
}
```

Keep your own saved theme model. `Theme` is not `@Serializable` on purpose. Saving it would change the type name in stored JSON and break old settings.

## Koin checks

If the app runs Koin `verify()` or `checkModules`, bind a `ThemeSource`, or exclude `ThemeDelegate` from the check.
`ThemeDelegate` needs a `ThemeSource` to be created.

## Move from an app `ThemeDelegate`

If the app has its own `ThemeDelegate` with the same name:

1. Delete the local `ThemeDelegate` and its binding.
2. Bind a `ThemeSource` as shown above.
3. Import `com.raxdenstudios.platform.ui.theme.ThemeDelegate` where it is used.

## Other theme files

`Spacing` (sizes from `xxSmall` 2dp to `xxLarge` 48dp), `Shapes`, `Typography`, `AppComposeTheme` and `PreviewTheme` (for previews) are in `com.raxdenstudios.platform.ui.theme`.

## See also

- [Components](components.md)
- [platform-ui README](../README.md)
