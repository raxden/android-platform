# Project plugin

This page covers `android-project-conventions`. Apply it only in the root `build.gradle.kts`. It sets up coverage, detekt and the sync tasks.

```kotlin
plugins {
    alias(libs.plugins.android.project.conventions)
}
```

## What it does

- Applies `nl.neotech.plugin.rootcoverage` and `dev.detekt`.
- Configures detekt. See [Static analysis](static-analysis.md).
- Configures the coverage report.
- Applies `dev.detekt` and `project-report` to every subproject.
- Registers three sync tasks. See [Syncing](syncing.md).

## Coverage

The root coverage plugin joins the results of all modules into one report.

- HTML and XML reports are on. CSV is off.
- It includes unit test and instrumented test results.
- It does not run the tests itself (`executeUnitTests` and `executeAndroidTests` are `false`). Run the tests first.
- `includeNoLocationClasses` is on, which helps with Robolectric.
- The build variant comes from the `buildType` property. The default is `debug`.

These classes are excluded from the report:

- Generated: `R`, `BuildConfig`, Room `*_Impl`, serializers, Compose singletons.
- Compose UI code: `preview`, `composable`, `theme`, `motion` and top-level `view` files. Screenshot tests cover them.
- Wiring: `di` packages, `App`, and `*Activity` classes.

The plugin also makes `coverageReport` run after the test tasks. So this works in one command:

```sh
./gradlew testDebugUnitTest coverageReport
```

### Kotlin Multiplatform modules

The root coverage plugin does not support KMP modules. It creates `coverageReport` for them but leaves it empty. `kmp-library-conventions` fills it, and adds the module to `rootCoverageReport`.

- The report has the code compiled for Android: `commonMain` and `androidMain`. iOS code has no coverage.
- The results come from the host tests. Device tests are not included.
- Files with `@JvmMultifileClass` do not appear in the report. JaCoCo skips the classes that Kotlin makes for them.
- The exclude list and the `coverage` property work as in other modules.

### The coverage property

Debug builds collect JaCoCo coverage by default. Pass `-Pcoverage=false` to turn it off. This disables AGP coverage and the JaCoCo agent on test tasks. Use it on CI jobs that only run tests.

```sh
./gradlew testDebugUnitTest -Pcoverage=false
```

The report needs coverage on. Do not pass the flag when you run `coverageReport`.

The code is in `extension/CoverageExtension.kt`. The same property is read by the application and library plugins.

## See also

- [Static analysis](static-analysis.md)
- [Syncing](syncing.md)
- [Getting started](getting-started.md)

Back to the [README](../README.md).
