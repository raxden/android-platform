# Screenshot tests

This page covers `android-screenshot-test-conventions`. It adds screenshot tests on the JVM with Roborazzi. No device is needed.

Apply it next to a library plugin. It does nothing for application modules.

```kotlin
plugins {
    alias(libs.plugins.android.compose.library.conventions)
    alias(libs.plugins.android.screenshot.test.conventions)
}
```

## What it does

- Applies the plugin `io.github.takahirom.roborazzi`.
- Sets `testOptions.unitTests.isIncludeAndroidResources = true` for library modules. Robolectric needs the merged resources.
- Stores the reference images in `src/test/snapshots` of each module. Commit them.
- Adds the catalog bundle `test-screenshot` with `testImplementationBundle`. It has the Compose BOM, Compose UI test, Robolectric and Roborazzi.

## Tasks

Replace `<:module>` with the module path.

| Task | Effect |
|------|--------|
| `<:module>:recordRoborazziDebug` | Records the reference images. Overwrites old ones. |
| `<:module>:verifyRoborazziDebug` | Fails if an image differs from its reference. |
| `<:module>:compareRoborazziDebug` | Writes diff images. Does not fail. |

A normal `testDebugUnitTest` also runs the screenshot tests, but it captures nothing.

## See also

- [Library plugins](plugins-library.md)
- [Dependency helpers](dependency-helpers.md)
- [Version catalog](version-catalog.md)
- [Roborazzi](https://github.com/takahirom/roborazzi)

Back to the [README](../README.md).
