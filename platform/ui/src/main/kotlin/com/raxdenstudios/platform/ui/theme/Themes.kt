package com.raxdenstudios.platform.ui.theme

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * App theme. Sets the system bar icon appearance from [darkTheme]; the host activity must call
 * `enableEdgeToEdge()` so the bars are transparent below API 35 too.
 */
@Composable
fun AppComposeTheme(
    colorScheme: ColorScheme = lightColorScheme(),
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    SetSystemBarsTheme(darkTheme)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content,
    )
}

@Composable
fun PreviewTheme(
    modifier: Modifier = Modifier,
    colorScheme: ColorScheme = lightColorScheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = {
            Column(
                modifier = modifier
                    .background(MaterialTheme.colorScheme.background),
            ) {
                content()
            }
        },
    )
}

@Composable
private fun SetSystemBarsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Both bars follow the app theme, which can differ from the system one: a light
            // navigation bar in a dark theme gets a white contrast scrim with 3-button navigation.
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
}
