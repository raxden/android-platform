package com.raxdenstudios.platform.ui.composable

import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.Color as ComposeColor

/**
 * A Material 3 [AlertDialog] whose system bar icons keep the appearance of the screen below it: dark icons over
 * the light theme's dim, light icons over the dark one. [Dialog.Simple] is built on it; use it directly for dialogs
 * that need their own slots.
 *
 * A Compose dialog is a floating window that dims the screen. Android paints the status bar icons over a dim that
 * the dialog window does not cover as if the background were dark (white icons), whatever the theme or the window
 * asks for (`DisplayPolicy.addStatusBarAppearanceRegionsForDimmingWindow`): white icons over the light grey dim of a
 * light theme. A dialog window that spans the whole screen decides the bar icons itself, so this dialog stretches
 * its window to the screen (the same system dim stays behind it), draws its own transparent bar backgrounds
 * (without `FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS` Android makes the bars opaque black with white icons,
 * `DisplayPolicy.configureStatusBarOpacity`) and lays the card out as before: centred, within the platform dialog
 * width and clear of the system bars and cutouts.
 *
 * ```kotlin
 * EdgeToEdgeAlertDialog(
 *     onDismissRequest = onDismiss,
 *     confirmButton = { TextButton(onClick = onConfirm) { Text("OK") } },
 *     title = { Text("Title") },
 *     text = { Text("Message") },
 * )
 * ```
 *
 * The parameters are the ones of Material 3's [AlertDialog], so a call to it migrates by renaming the function.
 *
 * @param onDismissRequest called on back and on a tap outside the card, unless [properties] turns them off.
 * @param confirmButton the main button of the dialog.
 * @param modifier applied to the dialog card, inside the platform dialog width and the system bar insets: a size
 *   or padding set here cannot push the card past them.
 * @param dismissButton the secondary button, if any.
 * @param icon the icon above the title, if any.
 * @param title the title, if any.
 * @param text the body, if any. The keyboard is left out of the insets the card keeps clear of, so the card does
 *   not jump when it opens; a dialog with a text field is not covered yet.
 * @param shape the card shape.
 * @param containerColor the card colour.
 * @param iconContentColor the colour of [icon].
 * @param titleContentColor the colour of [title].
 * @param textContentColor the colour of [text].
 * @param tonalElevation the card's tonal elevation.
 * @param properties back, outside-tap and secure-flag behaviour. Its `usePlatformDefaultWidth` and
 *   `decorFitsSystemWindows` are ignored: the dialog always spans the screen edge to edge and keeps the platform
 *   width itself.
 */
@Composable
fun EdgeToEdgeAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: ComposeColor = AlertDialogDefaults.containerColor,
    iconContentColor: ComposeColor = AlertDialogDefaults.iconContentColor,
    titleContentColor: ComposeColor = AlertDialogDefaults.titleContentColor,
    textContentColor: ComposeColor = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties(),
) {
    val safeDrawing = WindowInsets.safeDrawing
    val ime = WindowInsets.ime
    val insets = remember(safeDrawing, ime) { safeDrawing.exclude(ime) }
    val configuration = LocalConfiguration.current
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        // The layout node goes first, so the caller's modifier is measured within its limits.
        modifier = Modifier
            .then(
                ScreenSpanningDialogElement(
                    insets = insets,
                    maxWidth = platformDialogWidth(
                        smallestScreenWidthDp = configuration.smallestScreenWidthDp,
                        screenLayoutSize = configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK,
                    ),
                    barsAppearance = rememberHostBarsAppearance(),
                ),
            )
            .then(modifier),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        // The window gets the full width here and the full height from the modifier; edge to edge, so the
        // card keeps itself clear of the system bars.
        properties = DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
            securePolicy = properties.securePolicy,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    )
}

/**
 * Light (dark icons) or not, per bar, and whether Android adds its contrast scrim behind a transparent navigation
 * bar (3-button navigation; `null` before API 29, where it does not exist).
 */
private data class BarsAppearance(
    val lightStatusBars: Boolean,
    val lightNavigationBars: Boolean,
    val navigationBarContrastEnforced: Boolean?,
)

/**
 * The bar appearance of the screen that opens the dialog, or `null` outside an activity (previews). Read again when
 * the night mode changes, so a theme switch while the dialog is open keeps the icons right. Any other change the host
 * makes to its bar appearance while the dialog is open is not followed.
 */
@Composable
private fun rememberHostBarsAppearance(): BarsAppearance? {
    val window = LocalActivity.current?.window ?: return null
    val view = LocalView.current
    val uiMode = LocalConfiguration.current.uiMode
    return remember(window, view, uiMode) {
        val controller = WindowCompat.getInsetsController(window, view)
        BarsAppearance(
            lightStatusBars = controller.isAppearanceLightStatusBars,
            lightNavigationBars = controller.isAppearanceLightNavigationBars,
            navigationBarContrastEnforced = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced
            } else {
                null
            },
        )
    }
}

/**
 * The width a platform dialog takes at most, which `DialogProperties.usePlatformDefaultWidth` gave the dialog before
 * its window spanned the screen. Same buckets as the framework's `config_prefDialogWidth` (android-36 `data/res`):
 * 320dp in `values`, 440dp in `values-large` (screen size large or bigger) and 580dp in `values-sw600dp`. Smallest
 * width outranks screen size when Android picks a resource, hence the order. Mirrored from the configuration, so no
 * hidden resource is read; an OEM that overlays `config_prefDialogWidth` gets these defaults instead.
 *
 * @param smallestScreenWidthDp `Configuration.smallestScreenWidthDp`.
 * @param screenLayoutSize `Configuration.screenLayout` masked with `Configuration.SCREENLAYOUT_SIZE_MASK`.
 */
internal fun platformDialogWidth(
    smallestScreenWidthDp: Int,
    screenLayoutSize: Int,
): Dp = when {
    smallestScreenWidthDp >= SW600_SMALLEST_WIDTH_DP -> SW600_DIALOG_WIDTH
    screenLayoutSize >= Configuration.SCREENLAYOUT_SIZE_LARGE -> LARGE_DIALOG_WIDTH
    else -> PHONE_DIALOG_WIDTH
}

/**
 * The constraints the dialog card is measured with inside a window that spans the screen: [maxContentWidth] wide
 * at most, and clear of the insets on both sides, since the card is centred. Unbounded sizes stay unbounded and
 * the minimums never exceed the new maximums.
 *
 * @param constraints the window's constraints.
 * @param horizontalInset the larger of the left and right insets, in pixels.
 * @param verticalInset the larger of the top and bottom insets, in pixels.
 * @param maxContentWidth the platform dialog width, in pixels.
 */
internal fun dialogContentConstraints(
    constraints: Constraints,
    horizontalInset: Int,
    verticalInset: Int,
    maxContentWidth: Int,
): Constraints {
    val maxWidth = minOf(constraints.maxWidth.shrinkBy(2 * horizontalInset), maxContentWidth)
    val maxHeight = constraints.maxHeight.shrinkBy(2 * verticalInset)
    return Constraints(
        minWidth = minOf(constraints.minWidth, maxWidth),
        maxWidth = maxWidth,
        minHeight = minOf(constraints.minHeight, maxHeight),
        maxHeight = maxHeight,
    )
}

/** This bound minus [amount], never negative; an unbounded size stays unbounded. */
private fun Int.shrinkBy(
    amount: Int,
): Int = if (this == Constraints.Infinity) this else (this - amount).coerceAtLeast(0)

private data class ScreenSpanningDialogElement(
    val insets: WindowInsets,
    val maxWidth: Dp,
    val barsAppearance: BarsAppearance?,
) : ModifierNodeElement<ScreenSpanningDialogNode>() {

    override fun create(): ScreenSpanningDialogNode = ScreenSpanningDialogNode(
        insets = insets,
        maxWidth = maxWidth,
        barsAppearance = barsAppearance,
    )

    override fun update(
        node: ScreenSpanningDialogNode,
    ) {
        node.update(
            insets = insets,
            maxWidth = maxWidth,
            barsAppearance = barsAppearance,
        )
    }
}

/**
 * Applied to the dialog card, so it lives in the dialog's own composition: it reaches the dialog window to make it
 * span the screen with the host's bar appearance, and keeps the card within the platform dialog width and clear of
 * the system bars.
 */
private class ScreenSpanningDialogNode(
    private var insets: WindowInsets,
    private var maxWidth: Dp,
    private var barsAppearance: BarsAppearance?,
) : Modifier.Node(),
    LayoutModifierNode,
    CompositionLocalConsumerModifierNode {

    override fun onAttach() {
        spanDialogWindow()
        applyBarsAppearance()
    }

    fun update(
        insets: WindowInsets,
        maxWidth: Dp,
        barsAppearance: BarsAppearance?,
    ) {
        if (this.barsAppearance != barsAppearance) {
            this.barsAppearance = barsAppearance
            applyBarsAppearance()
        }
        if (this.insets != insets || this.maxWidth != maxWidth) {
            this.insets = insets
            this.maxWidth = maxWidth
            invalidateMeasurement()
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(
            dialogContentConstraints(
                constraints = constraints,
                horizontalInset = maxOf(insets.getLeft(this, layoutDirection), insets.getRight(this, layoutDirection)),
                verticalInset = maxOf(insets.getTop(this), insets.getBottom(this)),
                maxContentWidth = maxWidth.roundToPx(),
            ),
        )
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    /** The dialog window, or `null` when the card is not inside a dialog (previews). */
    private fun dialogWindow(): Window? = (currentValueOf(LocalView).parent as? DialogWindowProvider)?.window

    @Suppress("DEPRECATION")
    private fun spanDialogWindow() {
        val window = dialogWindow() ?: return
        // A floating window does not draw its bar backgrounds; once it controls the bars, Android would paint them
        // opaque black with white icons. Drawing them transparent leaves the dim visible below. The colours are
        // ignored from API 35, where edge to edge is enforced and the bars are always transparent.
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        }
        // Compose already lays an edge-to-edge dialog into the cutout; set here too, so the window keeps covering
        // the status bar whatever the Compose version does.
        window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = cutoutModeAlways() }
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
    }

    private fun applyBarsAppearance() {
        val window = dialogWindow() ?: return
        val appearance = barsAppearance ?: return
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = appearance.lightStatusBars
            isAppearanceLightNavigationBars = appearance.lightNavigationBars
        }
        val contrastEnforced = appearance.navigationBarContrastEnforced
        if (contrastEnforced != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = contrastEnforced
        }
    }

    /** `ALWAYS` exists from API 30; `SHORT_EDGES` does the same for a window that spans the screen before it. */
    private fun cutoutModeAlways(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    } else {
        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
}

private const val SW600_SMALLEST_WIDTH_DP = 600
private val SW600_DIALOG_WIDTH = 580.dp
private val LARGE_DIALOG_WIDTH = 440.dp
private val PHONE_DIALOG_WIDTH = 320.dp
