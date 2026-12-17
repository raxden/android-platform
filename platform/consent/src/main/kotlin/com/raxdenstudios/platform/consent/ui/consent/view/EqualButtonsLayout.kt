package com.raxdenstudios.platform.consent.ui.consent.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * Gives every button of [content] the same size: side by side when the longest text fits on one line, one above
 * the other when it does not (long translations, large fonts). So no answer looks more important than another.
 */
@Composable
internal fun EqualButtonsLayout(
    spacing: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        modifier = modifier,
        content = content,
    ) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val count = measurables.size
        val columnWidth = (constraints.maxWidth - gap * (count - 1)) / count
        val isSideBySide = measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= columnWidth }
        val width = if (isSideBySide) columnWidth else constraints.maxWidth
        val height = measurables.maxOf { it.maxIntrinsicHeight(width) }
        val placeables = measurables.map { it.measure(Constraints.fixed(width, height)) }
        val totalHeight = if (isSideBySide) height else height * count + gap * (count - 1)
        layout(constraints.maxWidth, totalHeight) {
            placeables.forEachIndexed { index, placeable ->
                if (isSideBySide) {
                    placeable.placeRelative(x = index * (width + gap), y = 0)
                } else {
                    placeable.placeRelative(x = 0, y = index * (height + gap))
                }
            }
        }
    }
}
