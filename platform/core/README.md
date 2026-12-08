# platform-core

The base module of the platform. It starts Koin, binds the common coroutine providers, and defines `Failure` and the use case interfaces.
Back to the [root README](../../README.md).

## What is inside

| Class | What it does |
|---|---|
| `DIApp`, `KoinDIApp` | The app DI graph. `KoinDIApp` starts Koin with the modules of all libraries. |
| `DILibrary`, `DIModule`, `FeatureDILibrary` | Building blocks to declare Koin modules. |
| `CoreDILibrary` | Binds `DispatcherProvider`, `CoroutineScopeProvider` and `WorkManager`. |
| `DIAppProvider`, `DIInitializer` | Start the app DI at app startup. See [Starting DI](docs/starting-di.md). |
| `Failure` | The domain error. It is carried in `Answer<T, Failure>`. |
| `SuspendUseCase`, `FlowUseCase` | Interfaces for use cases. |
| `Task.awaitAnswer` | Waits for a Play Services `Task` and returns an `Answer`. |

## Set up

1. Create the app DI by extending `KoinDIApp`. List the libraries in `provideLibs()`:

    ```kotlin
    class AppDIApp : KoinDIApp() {

        override fun provideLibs(): List<DILibrary> = listOf(
            CoreDILibrary(),
            UIDILibrary(),
            DeviceDILibrary(),
            AppDILibrary(),
        )
    }
    ```

2. Start it. The easy way is `DIInitializer`. See [Starting DI](docs/starting-di.md).

Koin keeps its default `allowOverride = true`. If two modules bind the same type, the module loaded last wins.
So list `CoreDILibrary()` first. An app binding listed later replaces a platform one.
Do not keep copies of bindings that a platform library already gives you.

## Common bindings (`CoreDILibrary`)

All are unqualified singletons:

| Type | Implementation |
|---|---|
| `DispatcherProvider` (commons-coroutines) | `DefaultDispatcherProvider()` |
| `CoroutineScopeProvider` (commons-coroutines) | `DefaultCoroutineScopeProvider(dispatcherProvider = get())` |
| `WorkManager` | `WorkManager.getInstance(androidContext())` |

Other libraries bind the types they own. For example, `DeviceDILibrary` binds `FirebaseAnalytics` and `PermissionsManager`.

## Failure

`Failure` is an open interface. The platform gives these types:

| Type | Meaning |
|---|---|
| `Failure.Network.Client` | HTTP 4xx. |
| `Failure.Network.Server` | HTTP 5xx. |
| `Failure.Network.Connection` | No connection, or a timeout. |
| `Failure.Network.Unknown` | Other network error. |
| `Failure.Unauthorized` | The caller is not allowed. |
| `Failure.ResourceNotFound` | The resource does not exist. |
| `Failure.Unknown` | Anything else. It can keep the `cause`. |

Rules:

- `message` is text for logs. It is not text for users. The UI chooses its text by failure type.
- `cause` is the technical origin. Use it for logs and reports only.
- `cause` is not part of equality. `Failure.Unknown("x") == Failure.Unknown("x", exception)`. `copy()` drops it.
- Do not keep a `Failure` in UI state or in `SavedStateHandle`. Map it to an `ErrorModel` first.
- Apps add their own failures with `sealed interface XFailure : Failure`.

```kotlin
answer.onFailure { failure ->
    failure.cause?.let { cause -> Timber.e(cause, failure.message) }
}
```

`Throwable.toUnknownError(errorMessage)` creates a `Failure.Unknown` with the message `"<errorMessage>: <throwable message>"`.
If the throwable has no message, it uses the class name.

## Use cases

```kotlin
interface SuspendUseCase<in Params, out Data> {
    suspend operator fun invoke(params: Params): Answer<Data, Failure>
}

interface FlowUseCase<in Params, out Data> {
    operator fun invoke(params: Params): Flow<Answer<Data, Failure>>
}
```

## Await a Play Services task

`Task<T>.awaitAnswer(errorMessage, timeout)` is in `com.raxdenstudios.platform.core.data.ext`.
It waits for a Google Play Services or Firebase `Task` and returns `Answer<T, Failure>`.

- After `timeout` (default 10 seconds) it returns a `Failure.Unknown` that says "timed out".
- Pass `Duration.INFINITE` to wait without a limit.
- A failed task becomes a `Failure.Unknown` that keeps the exception as `cause`.
- A cancelled task also becomes a `Failure.Unknown`.
- `Task<Void>.awaitUnitAnswer(...)` returns `Answer<Unit, Failure>` for tasks without a value.

```kotlin
suspend fun subscribe(topic: String): Answer<Unit, Failure> =
    firebaseMessaging.subscribeToTopic(topic).awaitUnitAnswer("Subscribe to $topic failed")

suspend fun token(): Answer<String, Failure> =
    firebaseMessaging.token.awaitAnswer("Get FCM token failed")
```

## See also

- [Starting DI with `DIInitializer`](docs/starting-di.md)
- [platform-device](../device/README.md) uses `DIInitializer` in its initializers.
- [Root README](../../README.md)
