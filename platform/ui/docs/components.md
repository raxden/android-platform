# Components

This page lists the Compose components of `platform-ui`. They are in the package `com.raxdenstudios.platform.ui.composable`.
Back to the [platform-ui README](../README.md).

## Rules for all components

- Every text is a `StringResource` and every image is an `ImageResource`.
- `modifier` applies to the component itself, never only to its label. You can pass sizes, paddings and test tags safely.
- Click callbacks are required for every button, icon button and `TopBar.Back`.
- Parameters follow the [Compose rules](https://mrmans0n.github.io/compose-rules): required parameters first, then `modifier`, then optional ones. Only a content slot can be last.
- Pass click callbacks by name (`onClick = { ... }`), not as a trailing lambda.
- Previews are next to each component.
- Components do not expose experimental Material 3 types, so you do not need `@OptIn(ExperimentalMaterial3Api::class)`.

## Buttons and bars

| Component | What it is |
|---|---|
| `Button.Default`, `Button.Transparent` | Material button with a centered `TitleLarge` label. `Transparent` has no container and no elevation. |
| `Button.Primary`, `Button.Secondary` | Full-width 56dp buttons: filled bold, and outlined. `Primary` plays `appearShine` by default. Pass `appearShine = false` to turn it off. |
| `Button.Card` | Selectable card with an icon over a label. Announced as a radio button. |
| `Button.TextArrow` | Clickable `LabelMedium` text with a right arrow, for "See all". |
| `IconButton.Default` | Primary icon button. `contentDescription` is required. |
| `IconButton.Back`, `IconButton.Close` | Back and close buttons. Their descriptions come from platform strings. |
| `IconButton.BackCircle` | 36dp primary circle with a back arrow, for content drawn under the top bar. |
| `TopBar.Back` | Top app bar with a back button. `backIcon` picks the icon. `onNavigationIconClick` is required. |
| `TopBar.Default` | Top app bar with an optional title and description, `actions` and a `navigationIcon` slot. |

Both top bars take `windowInsets`. Buttons and icon buttons take `enabled`.

## Text, input and layout

| Component | What it is |
|---|---|
| `Label.*` | One function per Material text style: `DisplayLarge` to `LabelSmall` (for example `Label.BodyMedium(text)`). |
| `Input.OutlinedTextField` | Outlined text field that hides the keyboard when it loses focus. |
| `Header.Section`, `Header.Subsection` | Section title after a double arrow, with a `trailing` slot or a `trailingText` and `onTrailingClick`. |
| `Item.Card.Default` | Card with a title, a description and leading, trailing and bottom slots. |
| `Item.Card` variants | `Navigation`, `Switch`, `RadioButton` and `Checkbox` versions of the item card. |
| `EmptyState.Default` | Centered picture, bold title, description and optional tip. The picture size is `EmptyStateDefaults.ImageSize` (200dp). `tintVectors = true` tints vector images. |
| `Spacer.Vertical`, `Spacer.Horizontal` | `Small()`, `Medium()`, `Large()` and `Custom(space)`. |
| `Spacer.System.NavigationBars`, `Spacer.System.StatusBar` | Spacers with the height of the system bars. |

## Dialogs and sheets

| Component | What it is |
|---|---|
| `Dialog.Simple` | Alert dialog with a title, a message, a confirm button and an optional dismiss button. `isVisible = false` shows nothing. |
| `EdgeToEdgeAlertDialog` | Material 3 `AlertDialog` with the same slots. Its system bar icons keep the look of the screen below. Its window uses the full screen with transparent bars. The card keeps the platform width (320, 440 or 580dp) and stays clear of system bars. To migrate, rename the function. |
| `BottomSheet.Simple` | Modal bottom sheet. One version takes a title and a message. Another takes a free `content` column. Both take a `primaryButton` and a `secondaryButton`. |

## Skeleton (loading placeholder)

`Skeleton.Container(visible, contentDescription) { ... }` shows its content as shimmering blocks while `visible` is true.

- Touches are blocked and accessibility only reads `contentDescription`.
- The layout and state of the content stay, so the screen does not jump when loading ends.
- Inside, mark each element with `Modifier.skeleton(Skeleton.current)` or `Modifier.skeletonText(Skeleton.current, lineHeight)`.

## Bottom navigation

`BottomNavigationBar` and `BottomNavigationBarItem` build a 64dp tab bar with a pill indicator, an optional badge and a show or hide animation (`visible`).
The bar holds no state. The app maps its own tab model to items:

```kotlin
BottomNavigationBar(visible = model.isVisible) {
    model.items.forEach { item ->
        BottomNavigationBarItem(
            modifier = Modifier.testTag(item.testTag),
            label = item.label,
            icon = item.icon,
            selectedIcon = item.selectedIcon,
            selected = item == model.selectedItem,
            badge = item.badge,
            onClick = { onItemClick(item) },
        )
    }
}
```

- `BottomNavigationBarDefaults` has the sizes, the enter and exit transitions and the 250ms selection animation.
- You can change `indicatorSpacing`, `labelSpacing`, `colorAnimationSpec` and `indicatorAnimationSpec`.
- When the system animations are off, the bar fades in 150ms instead of sliding.
- `Modifier.selectableTab` adds tab semantics that stay clickable while selected, so UiAutomator keeps the test tag.

## Press feedback

`Button.Default`, `Transparent`, `Primary`, `Secondary` and every `IconButton` read `LocalPressFeedback`.
`Button.Card` and `Button.TextArrow` ignore it.
The default is `PressFeedback.None`: no feedback. To shrink buttons while pressed and give a haptic tap, provide it once at the theme root:

```kotlin
CompositionLocalProvider(
    LocalPressFeedback provides PressFeedback(
        buttonPressedScale = 0.96f,
        iconButtonPressedScale = 0.88f,
        hapticsEnabled = true,
    ),
) {
    content()
}
```

`PressFeedback` is a plain class, not a data class. To change a value, create a new instance. Do not use `copy`.

## Icons

`com.raxdenstudios.platform.ui.theme.Icons` has the images used by the components:

| Icon | What it is |
|---|---|
| `BackArrow` | Small 8x13dp back arrow. The default of `IconButton.Back`, `BackCircle` and `TopBar.Back`. It mirrors in right-to-left layouts. |
| `ArrowBack` | Material arrow back (auto-mirrored). Pass it as `icon` or `backIcon` for the Material look. |
| `Close` | Material close cross. Used by `IconButton.Close`. |
| `DoubleArrow` | Double arrow at the start of `Header.Section`. |
| `KeyboardArrowRight` | Material right arrow at the end of `Button.TextArrow`. |
| `ChevronLeft`, `ChevronRight`, `LocationOn` | Material icons. |

## Strings

| Key | English | Used by |
|---|---|---|
| `platform_ui_back` | Back | `IconButton.Back`, `IconButton.BackCircle`, `TopBar.Back` |
| `platform_ui_close` | Close | `IconButton.Close` |
| `platform_ui_tab_selected` | Selected | `Modifier.selectableTab` |

## See also

- [Motion and haptics](motion-and-haptics.md)
- [Theme](theme.md)
- [platform-ui README](../README.md)
