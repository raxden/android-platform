# Getting started

This page shows how to use android-convention in an Android repo. It covers the files you need and the first plugins to apply.

## How the repo gets the code

A consumer repo keeps a plain copy of this repo in its `build-logic/` folder. It is not a Git submodule. The copy is committed in the consumer repo.

To get the first copy, take the `build-logic/` folder of another RaxdenStudios repo. After that, update it with `downloadGradleDependencies`. See [Syncing](syncing.md).

## Requirements

| Tool | Value |
|------|-------|
| JDK | 17 (`jdk` in the catalog) |
| Min SDK | 28 (`minSdk` in the catalog) |
| Compile and target SDK | 36 |
| Gradle | 9.4 (see `gradle/wrapper/gradle-wrapper.properties`) |

SDK and Java versions come from the version catalog. The keys are listed in `convention/src/main/kotlin/model/Versions.kt`. If a key is missing, the build fails with a clear message.

## Step 1: settings.gradle.kts

Include `build-logic` as a plugin build. Point the `libs` catalog to your `gradle/libraries.versions.toml`.

```kotlin
pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("./gradle/libraries.versions.toml"))
        }
    }
}
```

`build-logic/settings.gradle.kts` looks for the catalog in two places. First it tries `../gradle/libraries.versions.toml` (the host repo). If that file does not exist, it uses its own `gradle/libraries.versions.toml`.

## Step 2: root build.gradle.kts

Apply the project plugin in the root project.

```kotlin
plugins {
    alias(libs.plugins.android.project.conventions)
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
}
```

## Step 3: module build files

Pick the plugin that fits each module. The full list is in the [plugin overview](../README.md#plugins).

```kotlin
// app/build.gradle.kts
plugins {
    alias(libs.plugins.android.compose.application.conventions)
}

android {
    namespace = "com.example.app"
    defaultConfig { applicationId = "com.example.app" }
}
```

```kotlin
// feature/home/build.gradle.kts
plugins {
    alias(libs.plugins.android.compose.feature.conventions)
}

android { namespace = "com.example.app.feature.home" }
```

## Step 4: files an app needs

An app module needs two signing files in `config/`. See [Application plugins](plugins-application.md#signing).

## See also

- [Application plugins](plugins-application.md)
- [Library plugins](plugins-library.md)
- [Project plugin](plugin-project.md)
- [Syncing](syncing.md)

Back to the [README](../README.md).
