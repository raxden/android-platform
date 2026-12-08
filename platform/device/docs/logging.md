# Logging

This page explains the two logging classes of `platform-device`.
Back to the [platform-device README](../README.md).

## FirebaseCrashlyticsTree

`com.raxdenstudios.platform.device.logging.FirebaseCrashlyticsTree` is a Timber tree for release builds.
It records logged errors in Firebase Crashlytics as non-fatal issues.

- Only the levels `INFO` and above are logged.
- Only logs that have a throwable are sent. Plain messages are not.
- Connectivity errors are skipped: `UnknownHostException`, `ConnectException` and `SocketTimeoutException`. This also applies when they are the cause of the throwable or are named in the message. They are normal noise when the phone is offline.

The app must depend on Timber and Firebase Crashlytics itself.

```kotlin
if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree()) else Timber.plant(FirebaseCrashlyticsTree())
```

If the app uses androidx.startup, enable `TimberInitializer` instead. See [Startup initializers](startup-initializers.md).

## TimberCoroutineLogger

`com.raxdenstudios.platform.device.logging.TimberCoroutineLogger` is a commons `CoroutineLogger`.
It logs coroutine errors with Timber at error level.

`TimberCoroutineLogger.install()` sets it as the `defaultCoroutineLogger` of commons.
`defaultExceptionHandler` and `safeLaunch` use that logger. Call `install()` once at app start.
Errors go to the trees planted when they happen, so the order of planting and `install()` does not matter.

```kotlin
Timber.plant(FirebaseCrashlyticsTree())
TimberCoroutineLogger.install()
```

With androidx.startup, enable `CoroutineLoggerInitializer` instead.

## See also

- [Startup initializers](startup-initializers.md)
- [platform-device README](../README.md)
