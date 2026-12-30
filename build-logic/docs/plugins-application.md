# Application plugins

This page covers the plugins for the `:app` module. Use one of them in each application module.

| Plugin | Use for |
|--------|---------|
| `android-application-conventions` | App without Compose |
| `android-compose-application-conventions` | App with Compose |

Source files are in `convention/src/main/kotlin/`.

## android-application-conventions

Applies these plugins:

- `com.android.application`
- `com.google.devtools.ksp`
- `kotlin-parcelize`

Configures:

- `compileSdk`, `minSdk` and `targetSdk` from the catalog.
- Java source and target compatibility from the catalog. The Kotlin `jvmToolchain` uses `jdk`.
- `buildFeatures.buildConfig = true`.
- `testInstrumentationRunner = androidx.test.runner.AndroidJUnitRunner`.
- Packaging excludes for `META-INF/LICENSE.md`, `META-INF/LICENSE-notice.md` and `META-INF/*.kotlin_module`.
- Unit-test JVMs start with the Byte Buddy agent (`-javaagent`), so MockK never has to attach it at run time. The attach can fail on macOS after some Robolectric tests, and every MockK test after that fails with `Could not self-attach to current VM`. See `UnitTestExtension.kt`.

Build types:

| Build type | Settings |
|------------|----------|
| `debug` | `applicationIdSuffix = ".debug"`, minify off, debug signing, unit test coverage on (see below) |
| `release` | minify and resource shrinking on, release signing, ProGuard files, native debug symbols (`FULL`) |

For the release build, ProGuard uses `proguard-android-optimize.txt` and the module file `proguard-rules.pro`. Native debug symbols go into the AAB so Google Play can read native crashes.

### Dex class limit

`bundleRelease` runs `checkReleaseDexClassCount`. The build fails if a dex file of the AAB has more than 32,000 classes.

- **Why:** 64-bit Android 10 and 11 cannot find some classes when a dex file has more than 32,768. The app then crashes on start. The margin is for the classes that Google Play adds after the upload.
- **If it fails:** look for broad R8 keep rules, such as `-keep class * { ... }`. They can be in the app or in a library that you added or updated.
- **Limits:** the check reads the AAB only. `assembleRelease` and debug builds do not run it.

## android-compose-application-conventions

Applies `android-application-conventions` and adds:

- `org.jetbrains.kotlin.plugin.compose`
- `org.jetbrains.kotlin.plugin.serialization`
- `buildFeatures.compose = true`
- Packaging excludes for `META-INF/AL2.0` and `META-INF/LGPL2.1`
- Dependencies `kotlinx-serialization-json` and `kotlinx-collections-immutable`

## Signing

The plugin reads signing files from the `config/` folder in the root of the host repo.

| Build type | File |
|------------|------|
| `debug` | `config/debug.keystore`. The alias is `androiddebugkey` and the password is `android`. |
| `release` | `config/signing_release.properties` |

The release file has four keys. Use your own values.

```properties
storeFile=config/release.keystore
storePassword=<store password>
keyAlias=<key alias>
keyPassword=<key password>
```

`storeFile` is a path relative to the root of the host repo. If the release file does not exist, the plugin prints a message and the release signing config stays empty.

Do not commit `config/signing_release.properties` or the release keystore. The debug keystore uses the public Android defaults, so you can commit it.

## Coverage property

Debug builds collect JaCoCo coverage by default. Pass `-Pcoverage=false` to turn it off. See [Project plugin](plugin-project.md#coverage).

## See also

- [Library plugins](plugins-library.md)
- [Project plugin](plugin-project.md)
- [Getting started](getting-started.md)

Back to the [README](../README.md).
