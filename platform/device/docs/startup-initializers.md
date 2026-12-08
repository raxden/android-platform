# Startup initializers

This page explains the androidx.startup initializers of `platform-device` that set up logging, Crashlytics keys and the FCM token log.
They are in the package `com.raxdenstudios.platform.device.initializer`.
Back to the [platform-device README](../README.md).

## The initializers

| Initializer | What it does | `dependencies()` |
|---|---|---|
| `TimberInitializer` | Plants `Timber.DebugTree` when the app is debuggable. Otherwise plants `FirebaseCrashlyticsTree`. | none |
| `CoroutineLoggerInitializer` | Calls `TimberCoroutineLogger.install()`. | `TimberInitializer` |
| `CrashlyticsInitializer` | Sets the Crashlytics keys `app_version` (version name) and `app_version_code`. | none |
| `FCMTokenInitializer` | In debuggable apps, logs the FCM token with Timber (`FCM Token: <token>`). | `DIInitializer`, `TimberInitializer` |

These initializers do not use `BuildConfig`, because the library `BuildConfig` is fixed inside the AAR.

- `TimberInitializer` reads `ApplicationInfo.FLAG_DEBUGGABLE`. A release build with `debuggable=true` plants the debug tree. A debug build with `debuggable=false` plants the Crashlytics tree.
- `CrashlyticsInitializer` reads the app `PackageInfo`. Whether reports are collected is set by the app flag `firebase_crashlytics_collection_enabled` in the manifest.
- `FCMTokenInitializer` gets the token with `GetFCMTokenUseCase`, on `CoroutineScopeProvider.io`. A failure is logged with `Timber.e` and is not fatal. In other builds it does nothing.

## Enable them

The library manifest does not declare them. Add the ones you want to the androidx.startup provider of the app:

```xml
<provider
    android:name="androidx.startup.InitializationProvider"
    android:authorities="${applicationId}.androidx-startup"
    android:exported="false"
    tools:node="merge">
    <meta-data
        android:name="com.raxdenstudios.platform.device.initializer.TimberInitializer"
        android:value="androidx.startup" />
    <meta-data
        android:name="com.raxdenstudios.platform.device.initializer.CoroutineLoggerInitializer"
        android:value="androidx.startup" />
    <meta-data
        android:name="com.raxdenstudios.platform.device.initializer.CrashlyticsInitializer"
        android:value="androidx.startup" />
    <meta-data
        android:name="com.raxdenstudios.platform.device.initializer.FCMTokenInitializer"
        android:value="androidx.startup" />
</provider>
```

An initializer that another one lists in `dependencies()` also runs without its own entry.
For example, `CoroutineLoggerInitializer` alone already plants the Timber tree. Each initializer runs only once.

## Needs for `FCMTokenInitializer`

- The `Application` must implement `DIAppProvider`, because `DIInitializer` starts Koin first. See [Starting DI](../../core/docs/starting-di.md).
- It gets `GetFCMTokenUseCase` from `DeviceDILibrary` and `CoroutineScopeProvider` from `CoreDILibrary`. An app that does not load `CoreDILibrary` must bind `CoroutineScopeProvider` itself.
- `TimberInitializer` runs first, so the token is never logged before a tree exists.

## Start Koin after logging

If the app keeps its own `KoinInitializer`, list the platform initializers in its `dependencies()`:

```kotlin
class KoinInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        AppDIApp().initialize(context)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        TimberInitializer::class.java,
        CoroutineLoggerInitializer::class.java,
    )
}
```

An app initializer can depend on a library initializer. The reverse is not possible, because a library cannot name an app class.
So the recommended way is to use `DIInitializer` from platform-core instead of an app `KoinInitializer`.

## Do not enable two copies

If the app has its own copy of one of these initializers, delete the class and its `<meta-data>` entry.
If both stay, every log is written twice and every non-fatal is recorded twice. Also remove any `Timber.plant` call in `Application.onCreate`.

## See also

- [Logging](logging.md)
- [Starting DI](../../core/docs/starting-di.md)
- [platform-device README](../README.md)
