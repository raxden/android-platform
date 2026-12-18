package com.raxdenstudios.platform.whatsnew.test.screenshot

import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.View
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.roborazziSystemPropertyOutputDirectory
import com.raxdenstudios.platform.ui.theme.PreviewTheme
import java.util.Locale

/**
 * Robolectric SDK of the Shot tests: the one the other Robolectric tests use, so CI reuses its cached
 * `android-all` jar. SDK 35+ needs Java 21 to run under Robolectric and the build runs on Java 17.
 */
internal const val SNAPSHOT_SDK = 33

/** Robolectric qualifiers of the Shot tests: a medium phone like a Pixel 7/8 (411x914 dp, 420 dpi). */
internal const val SNAPSHOT_QUALIFIERS = "w411dp-h914dp-normal-long-notround-any-420dpi-keyshidden-nonav"

/**
 * Share of pixels a capture may differ from its golden image and still pass. Robolectric draws with the
 * same native renderer and fonts everywhere, but antialiasing can vary a few pixels between machines
 * (macOS arm64 records, Linux x86 verifies on CI).
 */
private const val CHANGE_THRESHOLD = 0.001f

private const val SNAPSHOT_TAG = "core_test_snapshot"

/** Mode a golden image is captured in; [suffix] ends its file name. */
internal enum class SnapshotTheme(
    val suffix: String,
    internal val uiModeNight: Int,
) {
    LIGHT(suffix = "light", uiModeNight = Configuration.UI_MODE_NIGHT_NO),
    DARK(suffix = "dark", uiModeNight = Configuration.UI_MODE_NIGHT_YES),
}

/**
 * Sets [content] on this rule and captures one golden image per [themes], named
 * `<name>[_<locale>]_<theme>.png` in the module's `src/test/snapshots`.
 *
 * Each capture switches the night mode (what `isSystemInDarkTheme()` reads) and the color scheme from
 * [colorScheme], and, with a [locale] (a BCP 47 tag such as `"es"` or `"pt-BR"`), the strings and the layout
 * direction. The content is wrapped in [PreviewTheme], as the `@Preview`s, on a background surface (as the
 * app's Scaffold, so text takes the theme's content color) and captured at its own size:
 * give a screen `fillMaxSize()` and a component its natural size.
 * The calling module must apply `android-screenshot-test-conventions`: Roborazzi and Robolectric are
 * compileOnly in this module.
 *
 * Captures happen only under `recordRoborazziDebug`, `verifyRoborazziDebug` or `compareRoborazziDebug`; a plain
 * `testDebugUnitTest` only composes the content.
 */
@OptIn(ExperimentalRoborazziApi::class)
internal fun ComposeContentTestRule.captureSnapshots(
    name: String,
    themes: List<SnapshotTheme> = SnapshotTheme.entries,
    locale: String? = null,
    colorScheme: (SnapshotTheme) -> ColorScheme = ::defaultColorScheme,
    content: @Composable () -> Unit,
) = captureThemes(
    name = name,
    themes = themes,
    locale = locale,
    colorScheme = colorScheme,
    content = content,
) { filePath, options ->
    onNodeWithTag(SNAPSHOT_TAG).captureRoboImage(filePath = filePath, roborazziOptions = options)
}

/**
 * Like [captureSnapshots], but captures the whole screen, so what lives in its own window shows up: bottom
 * sheets, dialogs, popups and tooltips. The image has the size of the screen (see `SNAPSHOT_QUALIFIERS`) instead
 * of the content's. Show the window's content from [content] (a tooltip needs its state shown there).
 *
 * With `mainClock.autoAdvance = false` (to freeze an infinite animation) the clock moves one frame per theme
 * change, so every capture is taken at the same animation time.
 */
@OptIn(ExperimentalRoborazziApi::class)
internal fun ComposeContentTestRule.captureScreenSnapshots(
    name: String,
    themes: List<SnapshotTheme> = SnapshotTheme.entries,
    locale: String? = null,
    colorScheme: (SnapshotTheme) -> ColorScheme = ::defaultColorScheme,
    content: @Composable () -> Unit,
) = captureThemes(
    name = name,
    themes = themes,
    locale = locale,
    colorScheme = colorScheme,
    content = content,
) { filePath, options ->
    captureScreenRoboImage(filePath = filePath, roborazziOptions = options)
}

private fun ComposeContentTestRule.captureThemes(
    name: String,
    themes: List<SnapshotTheme>,
    locale: String?,
    colorScheme: (SnapshotTheme) -> ColorScheme,
    content: @Composable () -> Unit,
    capture: (filePath: String, options: RoborazziOptions) -> Unit,
) {
    require(themes.isNotEmpty()) { "At least one theme is needed to capture $name" }
    var theme by mutableStateOf(themes.first())
    setContent {
        SnapshotEnvironment(
            theme = theme,
            locale = locale?.let(Locale::forLanguageTag),
        ) {
            PreviewTheme(colorScheme = colorScheme(theme)) {
                // A surface, as the app's Scaffold: it sets the content color, so text follows the theme.
                Surface(
                    modifier = Modifier.testTag(SNAPSHOT_TAG),
                    color = MaterialTheme.colorScheme.background,
                    content = content,
                )
            }
        }
    }
    val options = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(changeThreshold = CHANGE_THRESHOLD),
    )
    val fileName = listOfNotNull(name, locale).joinToString(separator = "_")
    themes.forEach { snapshotTheme ->
        theme = snapshotTheme
        waitForIdle()
        // A frozen clock applies the change only when it moves.
        if (!mainClock.autoAdvance) mainClock.advanceTimeByFrame()
        capture("${roborazziSystemPropertyOutputDirectory()}/${fileName}_${snapshotTheme.suffix}.png", options)
    }
}

/** Material baseline scheme of [theme]: the one the `@Preview`s draw with, as the app scheme lives in `:app`. */
internal fun defaultColorScheme(
    theme: SnapshotTheme,
): ColorScheme = when (theme) {
    SnapshotTheme.LIGHT -> lightColorScheme()
    SnapshotTheme.DARK -> darkColorScheme()
}

/**
 * Overrides the configuration seen by [content] with the night mode of [theme] and, when set, the [locale],
 * so resources and `isSystemInDarkTheme()` follow them without recreating the activity.
 */
@Composable
private fun SnapshotEnvironment(
    theme: SnapshotTheme,
    locale: Locale?,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val baseConfiguration = LocalConfiguration.current
    val configuration = remember(baseConfiguration, theme, locale) {
        Configuration(baseConfiguration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or theme.uiModeNight
            locale?.let { snapshotLocale ->
                setLocale(snapshotLocale)
                setLayoutDirection(snapshotLocale)
            }
        }
    }
    // Wraps instead of replacing the context, so code looking for the activity behind it still finds it.
    val context = remember(baseContext, configuration) {
        ContextThemeWrapper(baseContext, baseContext.theme).apply { applyOverrideConfiguration(configuration) }
    }
    val layoutDirection = when (configuration.layoutDirection) {
        View.LAYOUT_DIRECTION_RTL -> LayoutDirection.Rtl
        else -> LayoutDirection.Ltr
    }
    CompositionLocalProvider(
        LocalContext provides context,
        LocalConfiguration provides configuration,
        LocalResources provides context.resources,
        LocalLayoutDirection provides layoutDirection,
        content = content,
    )
}
