# Dependency helpers

This page covers the Kotlin helpers in `convention/src/main/kotlin/extension/`. Plugins use them. Module build files can import some of them.

## Bundle helpers

`DependencyExtension.kt` adds helpers that add a whole catalog bundle. Each entry goes to the right configuration by its name:

- A name with `bom` is added with `platform(...)`.
- A name with `compiler` goes to the KSP configuration.
- Other entries go to the normal configuration.

| Helper | Configuration | KSP configuration |
|--------|---------------|-------------------|
| `implementationBundle` | `implementation` | `ksp` |
| `debugImplementationBundle` | `debugImplementation` | none |
| `testImplementationBundle` | `testImplementation` | none |
| `androidTestImplementationBundle` | `androidTestImplementation` | `kspAndroidTest` |

`debugImplementationBundle` and `testImplementationBundle` handle `bom` only. A `compiler` entry in those bundles is added as a normal dependency.

```kotlin
import extension.implementationBundle

dependencies {
    implementationBundle(libs.bundles.room)
}
```

## Other helpers

| File | What it gives |
|------|---------------|
| `VersionCatalogExtensions.kt` | `libs`, `findLibraryOrThrow`, `findBundleOrThrow`, `findVersionOrThrow`. They fail with a clear message. These are `internal`: only the plugins use them. |
| `CommonExtension.kt` | `getProperty(key, default)` reads a Gradle property, then an environment variable. It also reads the signing file. |
| `CoverageExtension.kt` | `isCoverageEnabled` and `disableJacocoTestAgent()`. |
| `ProjectExtension.kt` | `downloadRepository`, used by the sync tasks. |
| `URLExtension.kt` | `downloadTo`, a file download with progress output. |
| `PublishingExtension.kt` | `getPublicationName()`, `getLibraryArtifactIds()` and `libraryModules()` for publishing builds. |

This repo has no publishing plugin. `PublishingExtension.kt` only finds modules that already apply a `publishLibrary` plugin. That plugin comes from the `android-publish-library` entry in the catalog.

## See also

- [Version catalog](version-catalog.md)
- [Contributing](contributing.md)

Back to the [README](../README.md).
