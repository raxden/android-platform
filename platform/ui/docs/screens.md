# Screens and navigation

This page explains the base classes for screens in `platform-ui`: state, events, actions, layout providers and navigation.
Back to the [platform-ui README](../README.md).

## The pieces

| Class | What it is |
|---|---|
| `UIState` | Base class of the screen state. |
| `UIEvent` | One-time events from the ViewModel to the screen (navigation, snackbar). Each has a random `id`. |
| `Action` | What the user does. The screen sends it to the ViewModel. Each has a random `id`. |
| `Params` | Marker interface for screen parameters. |
| `StateDelegate<UIS>` | Gives `uiState: StateFlow<UIS>` and `updateState { ... }`. `StateDelegateImpl` needs `initialUIState`. |
| `EventDelegate<UIE>` | Gives `viewEvent: Flow<UIE>` and `emitEvent(event)`. `EventDelegateImpl` uses a buffered channel. |
| `ActionDelegate<Action>` | The ViewModel implements `onAction(action)`. |
| `ScreenState` | Has `navController`, `snackbarHostState`, `orientation` and `showSnackBar(message)`. |
| `EventHandler<UIE>` | `handle(uiEvent, screenState, navigator)`. Runs for each event. |
| `LayoutProvider<UIS>` | Draws the whole screen from the state. |
| `ContentProvider<UIS>` | One part of the screen (content, top bar, bottom bar, dialogs). |
| `FeatureScreen` | Connects the ViewModel, the providers and the handlers. |
| `Component` | Like `FeatureScreen`, for a part of a screen. It has `Content(uiState)` and `handleUIEvent`. |

## How a screen works

A ViewModel implements `StateDelegate`, `EventDelegate` and `ActionDelegate`.
Use Kotlin delegation to reuse the `Impl` classes.

`FeatureScreen`, when you call it:

1. Locks the orientation from `screenState.orientation`.
2. Observes the lifecycle (`lifecycleEventObserver`) and the back stack (`backStackChangeHandler`), when you give them.
3. Collects `viewEvent` and passes each event to the `EventHandler`.
4. Collects `uiState` and calls `layoutProvider.Apply(paddingValues, screenState, uiState, onAction)`.

```kotlin
@Composable
fun MyScreen(
    paddingValues: PaddingValues,
    screenState: ScreenState,
    viewModel: MyViewModel = koinViewModel(),
    layoutProvider: LayoutProvider<MyUIState> = koinInject(),
    eventHandler: EventHandler<MyUIEvent> = koinInject(),
) {
    FeatureScreen(
        paddingValues = paddingValues,
        layoutProvider = layoutProvider,
        eventHandler = eventHandler,
        screenState = screenState,
        viewModel = viewModel,
    )()
}
```

`rememberDefaultScreenState()` creates a `ScreenState` with a `NavHostController` and a `SnackbarHostState`.

## Layout providers

`DefaultLayoutProvider(themeProvider, dialogProvider, contentProvider)` applies the theme, draws a `Surface` and then your content and dialogs.

`ScaffoldContentProvider(topBarProvider, bottomBarProvider, contentProvider)` builds a `Scaffold` with a `SnackbarHost`.
It removes the system bar padding that an outer Scaffold already applied.

Write your own `ContentProvider<UIS>` and implement `Content(paddingValues, screenState, uiState, onAction)`.

## Navigation

| Class | What it is |
|---|---|
| `Destination`, `Graph` | Marker interfaces for routes and graphs. |
| `GraphProvider` | Each feature gives `startDestination`, `graph` and `get(navGraphBuilder, paddingValues, screenState)`. |
| `Navigator` | `navigate(destination, navOptions)`, `navigate(intent)`, `navigateUp()`, `navigateToTopLevelDestination(destination)`. |
| `DefaultNavigator` | `Navigator` on top of a `NavHostController`. |
| `NavHostController.navigateToTopLevelDestination(destination)` | Pops to the start destination and uses `launchSingleTop`. |
| `BackStackChangeHandler` | `onBackStackChange(entry)`, called when the current back stack entry changes. |

## See also

- [Components](components.md)
- [Theme](theme.md)
- [platform-core](../../core/README.md): `Failure`, `SuspendUseCase`.
- [platform-ui README](../README.md)
