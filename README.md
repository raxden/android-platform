# Android Platform

[![CI](https://github.com/raxden/android-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/raxden/android-platform/actions/workflows/ci.yml)
[![Publish](https://github.com/raxden/android-platform/actions/workflows/ci_publish.yml/badge.svg)](https://github.com/raxden/android-platform/actions/workflows/ci_publish.yml)
[![codecov](https://codecov.io/gh/raxden/android-platform/branch/master/graph/badge.svg)](https://codecov.io/gh/raxden/android-platform)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)

Android Platform is a set of shared Android libraries for the RaxdenStudios apps.
They are built on Jetpack Compose, Kotlin coroutines, Koin and Firebase.
`platform-core` is a Kotlin Multiplatform library: it also works on iOS. `platform-billing` and `platform-cloudsync` are too, but on iOS they only compile: there is no store and no account or network yet, so they do not work there.

Requirements: min SDK 28, target SDK 36, Kotlin 2.3, Java 17.

## Modules

| Artifact | What it does |
|---|---|
| `platform-bom` | Bill of Materials. Keeps all module versions compatible. |
| [`platform-announcement`](platform/announcement/README.md) | Free-text push announcements (to everyone or to one device): checks, daily limit and posting. |
| [`platform-auth`](platform/auth/README.md) | Optional user account: Sign in with Google (Credential Manager) on Firebase Auth, ID tokens, sign-out and account deletion. |
| [`platform-billing`](platform/billing/README.md) | Premium with one-time products of Google Play: purchase, restore, sync and the Premium stored on the device. On iOS it only compiles. |
| [`platform-cloudsync`](platform/cloudsync/README.md) | Keeps one document per account in line between the devices of the user and the API of the app: conflicts, first sync, backup and background upload. On iOS it only compiles. |
| [`platform-consent`](platform/consent/README.md) | Asks for the data consent where the law needs it, and turns Firebase Analytics and Crashlytics on or off. |
| [`platform-core`](platform/core/README.md) | Dependency injection setup, startup of Koin, `Failure`, use case interfaces. |
| [`platform-ui`](platform/ui/README.md) | Compose components, theme, screen base classes and navigation helpers. |
| [`platform-device`](platform/device/README.md) | Logging, startup initializers, in-app update, review and share, Firebase Cloud Messaging (FCM), location, permissions. |
| [`platform-engagement`](platform/engagement/README.md) | Asks for an app review or a share at good moments, without nagging. |
| [`platform-featureflag`](platform/featureflag/README.md) | Remote feature flags, typed parameters and A/B experiments from Firebase Remote Config. |
| [`platform-games`](platform/games/README.md) | Google Play Games Services v2: sign-in, achievements, leaderboards and their screens. |
| [`platform-network`](platform/network/README.md) | OkHttp and Retrofit setup, Chucker, and `NetworkError` to `Failure` mapping. |
| [`platform-notification`](platform/notification/README.md) | Notification permission and FCM topics per UTC offset. |
| [`platform-whatsnew`](platform/whatsnew/README.md) | Shows the news of the installed version once, in a bottom sheet, after an app update. |

## Add the libraries to an app

Libraries are published to `https://maven.raxdenstudios.com`.
Add this repository to `settings.gradle.kts` of the app:

```kotlin
dependencyResolutionManagement {
    repositories {
        maven("https://maven.raxdenstudios.com") {
            name = "raxdenstudios"
            content { includeGroup("com.raxdenstudios") }
        }
        google()
        mavenCentral()
    }
}
```

Then use the BOM. It sets the version of every module:

```kotlin
dependencies {
    implementation(platform("com.raxdenstudios:platform-bom:<version>"))

    implementation("com.raxdenstudios:platform-core")
    implementation("com.raxdenstudios:platform-ui")
    implementation("com.raxdenstudios:platform-device")
}
```

The group is `com.raxdenstudios`. The artifact names are in the table above.
The current version of a module is in its `version.properties` file.
The BOM is tagged with its bare version (for example `3.0.3`).

## Build and test

```bash
./gradlew build          # compile all modules
./gradlew test           # unit tests
./gradlew compileKotlinIosArm64 compileKotlinIosSimulatorArm64   # iOS code of platform-core, platform-billing and platform-cloudsync
./gradlew jacocoTestReport   # coverage reports
```

Code style files are in [`config/`](config/): `checkstyle/` and `detekt/`.
The Gradle convention plugins are in `build-logic/`. They are copied from the `android-convention` repository: do not edit them here.

## Publishing

Every merge to `master` that changes a library publishes a new version.
See [Publishing](docs/publishing.md) for the steps, the required secrets and how to recover a failed run.

## License

Apache License 2.0. See [`LICENSE.txt`](LICENSE.txt).
