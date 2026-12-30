# Android Convention

[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)

Shared Gradle build logic for the RaxdenStudios Android repos. Each repo keeps a copy of it in `build-logic/`.

## What it provides

- Convention plugins: ready-made Gradle setup for apps, libraries and features.
- A shared version catalog: `gradle/libraries.versions.toml`.
- A shared detekt rule file: `config/detekt/detekt.yml`.
- Gradle tasks that update the copy in each repo.

A convention plugin is a small Gradle plugin that holds the build setup shared by many modules. A module applies the plugin instead of repeating the setup.

## Plugins

| Plugin | Use for | Details |
|--------|---------|---------|
| `android-project-conventions` | Root project only: coverage, detekt, sync tasks | [Project plugin](https://github.com/raxden/android-convention/blob/master/docs/plugin-project.md) |
| `android-application-conventions` | `:app` module without Compose | [Application plugins](https://github.com/raxden/android-convention/blob/master/docs/plugins-application.md) |
| `android-compose-application-conventions` | `:app` module with Compose | [Application plugins](https://github.com/raxden/android-convention/blob/master/docs/plugins-application.md) |
| `android-library-conventions` | Library module without Compose | [Library plugins](https://github.com/raxden/android-convention/blob/master/docs/plugins-library.md) |
| `android-feature-conventions` | Feature module without Compose | [Library plugins](https://github.com/raxden/android-convention/blob/master/docs/plugins-library.md) |
| `android-compose-library-conventions` | Library module with Compose | [Library plugins](https://github.com/raxden/android-convention/blob/master/docs/plugins-library.md) |
| `android-compose-feature-conventions` | Feature module with Compose | [Library plugins](https://github.com/raxden/android-convention/blob/master/docs/plugins-library.md) |
| `kmp-library-conventions` | Kotlin Multiplatform library module (Android and iOS) without Compose | [Library plugins](https://github.com/raxden/android-convention/blob/master/docs/plugins-library.md#kmp-library-conventions) |
| `android-screenshot-test-conventions` | Screenshot tests with Roborazzi | [Screenshot tests](https://github.com/raxden/android-convention/blob/master/docs/screenshot-tests.md) |

In a build file, use the alias from the catalog. The alias replaces dashes with dots:

```kotlin
plugins {
    alias(libs.plugins.android.compose.feature.conventions)
}
```

## Quick start

1. Copy `build-logic/` from another RaxdenStudios repo into your repo. Copy `gradle/libraries.versions.toml` too.
2. In `settings.gradle.kts`, add `includeBuild("build-logic")` to `pluginManagement`.
3. In the root `build.gradle.kts`, apply `libs.plugins.android.project.conventions`.
4. In each module, apply the plugin that fits its type.

Full steps are in [Getting started](https://github.com/raxden/android-convention/blob/master/docs/getting-started.md).

## Requirements

JDK 17, Min SDK 28, Gradle 9.4. These values come from the version catalog.

## Update a repo

```sh
./gradlew downloadDependencies
```

This downloads the latest `master` into `build-logic/`, the catalog and `config/`. See [Syncing](https://github.com/raxden/android-convention/blob/master/docs/syncing.md).

## Documentation

| Page | Content |
|------|---------|
| [Getting started](https://github.com/raxden/android-convention/blob/master/docs/getting-started.md) | Set up a repo |
| [Application plugins](https://github.com/raxden/android-convention/blob/master/docs/plugins-application.md) | App plugins and signing |
| [Library plugins](https://github.com/raxden/android-convention/blob/master/docs/plugins-library.md) | Library and feature plugins |
| [Project plugin](https://github.com/raxden/android-convention/blob/master/docs/plugin-project.md) | Root plugin, coverage |
| [Screenshot tests](https://github.com/raxden/android-convention/blob/master/docs/screenshot-tests.md) | Roborazzi plugin |
| [Dependency helpers](https://github.com/raxden/android-convention/blob/master/docs/dependency-helpers.md) | Bundle helpers and Kotlin helpers |
| [Version catalog](https://github.com/raxden/android-convention/blob/master/docs/version-catalog.md) | Catalog layout, bundles, updates |
| [Static analysis](https://github.com/raxden/android-convention/blob/master/docs/static-analysis.md) | detekt setup and rules |
| [Syncing](https://github.com/raxden/android-convention/blob/master/docs/syncing.md) | Download tasks |
| [Contributing](https://github.com/raxden/android-convention/blob/master/docs/contributing.md) | Add or change a plugin |

## Background

The approach is based on [Herding Elephants](https://developer.squareup.com/blog/herding-elephants/) and [Idiomatic Gradle](https://github.com/jjohannes/idiomatic-gradle).

## License

Apache License 2.0. See the [license text](https://www.apache.org/licenses/LICENSE-2.0).

Copyright 2022 Ángel Gómez
