# Library plugins

This page covers the plugins for library and feature modules. Use them for every module that is not the app.

| Plugin | Use for |
|--------|---------|
| `android-library-conventions` | Library module without Compose |
| `android-feature-conventions` | Feature module without Compose |
| `android-compose-library-conventions` | Library module with Compose |
| `android-compose-feature-conventions` | Feature module with Compose |
| `kmp-library-conventions` | Kotlin Multiplatform (KMP) library module without Compose |

## How they relate

```
android-library-conventions
├── android-feature-conventions
└── android-compose-library-conventions
    └── android-compose-feature-conventions
```

`kmp-library-conventions` stands alone: a KMP module uses other Android and Kotlin plugins.

The feature plugins add nothing. They only apply their parent. Use them so the build file shows the module type.

## android-library-conventions

Applies:

- `com.android.library`
- `com.google.devtools.ksp`
- `kotlin-parcelize`

Configures:

- `compileSdk` and `minSdk` from the catalog.
- `testOptions.targetSdk` from the catalog. This is used by instrumented tests.
- Java source and target compatibility from the catalog. The Kotlin `jvmToolchain` uses `jdk`.
- Debug build type: minify off, unit test coverage on (see [Project plugin](plugin-project.md#coverage)).
- Packaging excludes for `META-INF/LICENSE.md` and `META-INF/LICENSE-notice.md`.
- Unit-test JVMs start with the Byte Buddy agent (`-javaagent`), so MockK never has to attach it at run time. The attach can fail on macOS after some Robolectric tests, and every MockK test after that fails with `Could not self-attach to current VM`. See `UnitTestExtension.kt`.

## android-feature-conventions

Applies `android-library-conventions` only.

## android-compose-library-conventions

Applies `android-library-conventions` and adds:

- `org.jetbrains.kotlin.plugin.compose`
- `buildFeatures.compose = true`
- Packaging excludes for `META-INF/AL2.0` and `META-INF/LGPL2.1`
- Dependency `kotlinx-collections-immutable`

## android-compose-feature-conventions

Applies `android-compose-library-conventions` only.

## kmp-library-conventions

For a library that shares code between Android and iOS. Do not apply `android-library-conventions` in the same module.

Applies:

- `org.jetbrains.kotlin.multiplatform`
- `com.android.kotlin.multiplatform.library`

It does not apply KSP or `kotlin-parcelize`. Add them in the module if you need them.

Configures:

- Targets: `android`, `iosArm64` and `iosSimulatorArm64`.
- `compileSdk`, `minSdk`, the Kotlin JVM target and the `jvmToolchain` from the catalog.
- Android host tests (unit tests on the JVM), with coverage and the Byte Buddy agent. They live in `src/androidHostTest/kotlin`. Tests in `src/commonTest/kotlin` run with them too.
- A `testDebugUnitTest` task. A KMP module has no build types, so without this task CI skips its tests and still passes.
- The sources of the `detekt` task (see [Static analysis](static-analysis.md#kotlin-multiplatform-modules)).
- The coverage reports (see [Project plugin](plugin-project.md#kotlin-multiplatform-modules)).

```kotlin
// libraries/core/build.gradle.kts
plugins {
    alias(libs.plugins.kmp.library.conventions)
}

kotlin {
    android {
        namespace = "com.example.core"
    }
    sourceSets {
        commonMain.dependencies {
            api(libs.coroutines.core)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.truth)
        }
    }
}
```

Good to know:

- To run one test, use `testAndroidHostTest --tests "..."`. The `testDebugUnitTest` task has no `--tests` option.
- Do not call `withHostTest {}` in the module. The plugin already did it, and a second call fails. To change a test option, use `compilations.withType<KotlinMultiplatformAndroidHostTestCompilation>().configureEach { isReturnDefaultValues = true }` inside `android {}`.
- Pull request checks do not compile the iOS code. Run `compileKotlinIosArm64` to check it.
- `android-versioning` and `android-publish-library` support KMP modules from version `0.58.0`. With an older version the build fails with ``requires an `plugin` to be applied``.

## Example

```kotlin
// core/network/build.gradle.kts
plugins {
    alias(libs.plugins.android.library.conventions)
}

android {
    namespace = "com.example.app.core.network"
}
```

## Screenshot tests

To add screenshot tests to a library module, also apply [`android-screenshot-test-conventions`](screenshot-tests.md).

## See also

- [Application plugins](plugins-application.md)
- [Screenshot tests](screenshot-tests.md)
- [Dependency helpers](dependency-helpers.md)

Back to the [README](../README.md).
