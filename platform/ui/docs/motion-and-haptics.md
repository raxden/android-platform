# Motion and haptics

This page covers the small animation and vibration helpers of `platform-ui`.
Back to the [platform-ui README](../README.md).

Each app keeps its own durations and springs. Only the tools are shared.

| API | Package | What it does |
|---|---|---|
| `rememberReducedMotion()` | `motion` | True when the system turned animations off. Previews always animate. It is read once per composition. |
| `isReducedMotion(context)` | `motion` | The same check outside composition, for example in navigation transitions. It reads the value when you call it. |
| `Modifier.pressScale(interactionSource, pressedScale, hapticOnPress, animationSpec)` | `motion` | Shrinks the element while it is pressed, with a spring. The scale still works with reduced motion. |
| `Modifier.appearShine(shape)` | `motion` | A soft light crosses the element once after it appears. It plays again each time the element attaches (list items, destinations you enter again). It is skipped with reduced motion. |
| `AppHaptics`, `rememberAppHaptics()` | `haptic` | `tap`, `softTap`, `tick`, `confirm`, `error`, `reject`. Each uses the best `HapticFeedbackConstants` value for the API level. |

```kotlin
val haptics = rememberAppHaptics()

Modifier.pressScale(
    interactionSource = interactionSource,
    pressedScale = 0.96f,
    hapticOnPress = true,
)

haptics.confirm()
```

To apply scale and haptics to all buttons at once, use `LocalPressFeedback`. See [Components](components.md#press-feedback).

## See also

- [Components](components.md)
- [platform-ui README](../README.md)
