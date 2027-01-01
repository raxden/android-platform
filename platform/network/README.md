# platform-network

The network setup for apps: OkHttp, Retrofit, Gson and Chucker, bound in Koin. It also maps network errors to `Failure`.
Back to the [root README](../../README.md).

## What is inside

| Class | What it does |
|---|---|
| `NetworkDILibrary` | Koin library that binds the network classes. |
| `APIDataProvider` | Interface with the API `baseUrl`. The app implements it. |
| `NetworkError<*>.toFailure()` | Maps a commons `NetworkError` to `Failure.Network`. |

The module depends on `platform-core` and exposes `commons-network` (`NetworkError`, `HttpClientFactory`) in its API.

## Set up

Add `NetworkDILibrary()` to `provideLibs()`:

```kotlin
override fun provideLibs(): List<DILibrary> = listOf(
    CoreDILibrary(),
    NetworkDILibrary(),
    // ...
)
```

Then build your API with the bound `Retrofit.Builder`:

```kotlin
single<MyApi> {
    get<Retrofit.Builder>()
        .baseUrl(get<APIDataProvider>().baseUrl)
        .build()
        .create(MyApi::class.java)
}
```

`APIDataProvider` is only an interface. The library does not bind it. The app can bind its own:

```kotlin
single<APIDataProvider> {
    object : APIDataProvider {
        override val baseUrl: String = BuildConfig.API_URL
    }
}
```

## What `NetworkDILibrary` binds

| Type | What it is |
|---|---|
| `Cache` | 50 MiB disk cache in the `responses` folder of the app cache directory. |
| `RetryInterceptor` | Default retry interceptor from commons-network. |
| `HttpLoggingInterceptor` | Logs request headers with Timber (tag `OkHttp`). |
| `ChuckerInterceptor` | Chucker collector, with a notification and one hour of history. |
| `CacheOfflineInterceptor`, `CacheNetworkInterceptor`, `CacheLoggerInterceptor` | Response cache handling from commons-network. |
| `SSLSocketFactory?`, `X509TrustManager?` | Both `null` by default. Override them if you need custom SSL. |
| `HttpClientFactory` | `DefaultHttpClientFactory` built with the interceptors above. |
| `OkHttpClient` | Created by the `HttpClientFactory`. |
| `Gson` | Reads only fields with `@Expose`. |
| `Retrofit.Builder` | Uses the `OkHttpClient`, `NetworkResponseAdapterFactory` and Gson. |

The `ChuckerInterceptor` is bound, but this module does not pass it to `DefaultHttpClientFactory`. Add it yourself where you need it.
Chucker is the full library in debug builds and the no-op library in release builds.

## Minified builds

The module ships the R8 rule that `NetworkResponse<Body, ErrorBody>` needs in Retrofit services with suspend functions.
Without it, every call fails in release builds. Add `@SerializedName` to the fields of your Gson models: `@Expose` alone
lets R8 rename them.

## NetworkError to Failure

`NetworkError<*>.toFailure()` is in `com.raxdenstudios.platform.network.ext`.
It keeps the message and drops the code and the body:

| `NetworkError` | `Failure.Network` |
|---|---|
| `Client` | `Client` |
| `Server` | `Server` |
| `Network` | `Connection` |
| `Unknown` | `Unknown` |

```kotlin
val answer: Answer<User, Failure.Network> = response
    .toAnswer(errorMessage = "Load user")
    .thenFailure { error -> error.toFailure() }
```

Use it in a remote data source, so you do not need a mapper in each module.
If you need the error body (for example an API error code), read it before you call `toFailure()`.

## See also

- [platform-core](../core/README.md): `Failure`.
- [Root README](../../README.md)
