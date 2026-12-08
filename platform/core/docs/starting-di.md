# Starting DI

This page explains how an app starts Koin with `DIInitializer` of `platform-core`.
Back to the [platform-core README](../README.md).

## What it is

`com.raxdenstudios.platform.core.initializer.DIInitializer` is an androidx.startup initializer.
It starts the app DI. Other initializers that need Koin list it in their `dependencies()`.
So no library needs to know the app's own Koin initializer.

How `create` works:

- If Koin is already started (`GlobalContext.getOrNull() != null`), it does nothing.
- If not, it casts `context.applicationContext` to `DIAppProvider` and calls `diApp.initialize(context)`.
- If the `Application` does not implement `DIAppProvider`, it throws an `IllegalStateException` that names the class to implement.
- `dependencies()` is empty. Starting Koin needs nothing else.

It runs in every process that runs the androidx.startup `InitializationProvider`.
A multi-process app starts DI in each of these processes.

## Set up

1. The app `Application` implements `DIAppProvider`.
   Build the `DIApp` in a property or in the constructor, never in `onCreate`: App Startup runs before `onCreate`.

    ```kotlin
    class App : Application(), DIAppProvider {
        override val diApp: DIApp = AppDIApp()
    }
    ```

2. Delete the app's own `KoinInitializer`. Add `DIInitializer` to the manifest:

    ```xml
    <provider
        android:name="androidx.startup.InitializationProvider"
        android:authorities="${applicationId}.androidx-startup"
        android:exported="false"
        tools:node="merge">
        <meta-data
            android:name="com.raxdenstudios.platform.core.initializer.DIInitializer"
            android:value="androidx.startup" />
    </provider>
    ```

    The library manifest does not declare it. You must enable it.
    The entry is optional when another enabled initializer lists `DIInitializer` in its `dependencies()`. Keep it anyway if nothing else depends on it, or Koin never starts.

3. An app initializer that uses Koin in `create` lists `DIInitializer`.
   If it logs, it also lists `TimberInitializer` from `platform-device`. `DIInitializer` does not order Timber before Koin.

    ```kotlin
    class FcmTokenInitializer : Initializer<Unit>, KoinComponent {

        override fun create(context: Context) {
            // get<...>() is safe here: Koin is already started.
        }

        override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
            DIInitializer::class.java,
            TimberInitializer::class.java,
        )
    }
    ```

## Keeping an app `KoinInitializer`

Delete it. If you keep it while another initializer depends on `DIInitializer`, the order is not defined.
Then `startKoin` can throw `KoinApplicationAlreadyStartedException`.
If it must stay, it has two safe options:

- List `DIInitializer::class.java` in its `dependencies()`. Then it has nothing left to do, so delete it.
- Start Koin only when `GlobalContext.getOrNull() == null`.

## Tests

A test `Application` (Robolectric, instrumentation) that does not start the real DI has two options:

- Implement `DIAppProvider`.
- Remove the initializer from the merged manifest, and also every enabled initializer that depends on it:

    ```xml
    <meta-data
        android:name="com.raxdenstudios.platform.core.initializer.DIInitializer"
        tools:node="remove" />
    ```

`tools:node="remove"` is not enough alone. App Startup still runs `DIInitializer` as a dependency of another initializer.

If a test starts Koin before App Startup runs, `DIInitializer` sees Koin started and does nothing.

## A note on failed starts

"Already started" means the global Koin context exists. `startKoin` creates it before it loads the modules.
So if the first start throws after that point, a later call does not retry.

## See also

- [platform-core README](../README.md)
- [platform-device initializers](../../device/docs/startup-initializers.md)
- [platform-featureflag](../../featureflag/README.md): `FeatureFlagInitializer` depends on `DIInitializer`.
