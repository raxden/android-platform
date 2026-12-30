# Version catalog

This page covers `gradle/libraries.versions.toml`. It is the shared version catalog for all RaxdenStudios Android repos.

## Sections

| Section | Content |
|---------|---------|
| `[versions]` | Toolchain (`jdk`, `minSdk`, `targetSdk`, `compileSdk`), AGP, Kotlin, KSP, libraries and BOM versions |
| `[libraries]` | Library aliases, grouped by topic (AndroidX, Compose, Firebase, Hilt, Koin, Room, testing...) |
| `[plugins]` | External plugins and the plugins defined by this repo |
| `[bundles]` | Groups of libraries added in one line |

Keys used by the convention plugins (`model/Versions.kt`): `minSdk`, `compileSdk`, `targetSdk`, `sourceCompatibility`, `targetCompatibility`, `jdk`.

## Library rules

- Compose libraries have no version. The `androidx-compose-bom` sets it.
- Firebase libraries use `firebase-bom`.
- RaxdenStudios libraries use `commons-bom` and `platform-bom`.
- In a KMP module, use `coroutines-core` in `commonMain` and `coroutines-android` in `androidMain`.
- A comment in the file explains each pinned version (for example `material-kolor`).

## Plugin aliases of this repo

The `[plugins]` section ends with the plugins of this repo. Use them as `libs.plugins.<alias>`, with dots in place of dashes.

| Alias | Plugin id |
|-------|-----------|
| `android-application-conventions` | `android-application-conventions` |
| `android-compose-application-conventions` | `android-compose-application-conventions` |
| `android-library-conventions` | `android-library-conventions` |
| `android-feature-conventions` | `android-feature-conventions` |
| `android-compose-library-conventions` | `android-compose-library-conventions` |
| `android-compose-feature-conventions` | `android-compose-feature-conventions` |
| `android-project-conventions` | `android-project-conventions` |
| `android-screenshot-test-conventions` | `android-screenshot-test-conventions` |
| `kmp-library-conventions` | `kmp-library-conventions` |

## Bundles

Add a bundle with a [dependency helper](dependency-helpers.md).

| Bundle | Use |
|--------|-----|
| `android-compose`, `debug-android-compose` | Compose UI libraries |
| `android-material`, `android-media3`, `android-workmanager` | Material, media and background work |
| `koin`, `hilt`, `room`, `firebase` | DI, database and Firebase |
| `okhttp3`, `retrofit2` | Networking |
| `test`, `test-coroutines`, `test-android-compose`, `test-screenshot` | Tests (and more: `test-hilt`, `test-room`, `test-espresso`, `test-mockwebserver`) |

Check the file for the full list.

## Plugin classpath

The `convention` module needs the Gradle plugins it applies. The catalog has entries ending in `-gradlePlugin` for this: AGP, Kotlin, Compose, serialization, KSP, rootcoverage, detekt and Roborazzi. `convention/build.gradle.kts` adds them with `implementation`.

## Automatic updates

The workflow `.github/workflows/ci_update_dependencies.yml` updates `commons-bom` and `platform-bom`. The commons and platform repos send a `repository_dispatch` event after they publish. The workflow runs `.github/scripts/update_dependency_version.sh`. The script checks the version format, never lowers a version, edits the file and pushes a commit `chore: update <key> to <version>`. If the push is rejected, it fetches the branch again and retries.

To test the script offline, run `bash .github/scripts/tests/update_dependency_version_test.sh`.

All other versions change by hand.

## Where consumers get it

`downloadGradleDependencies` copies this file to the consumer's `gradle/libraries.versions.toml`. It overwrites the consumer file. See [Syncing](syncing.md).

## See also

- [Dependency helpers](dependency-helpers.md)
- [Syncing](syncing.md)
- [Contributing](contributing.md)

Back to the [README](../README.md).
