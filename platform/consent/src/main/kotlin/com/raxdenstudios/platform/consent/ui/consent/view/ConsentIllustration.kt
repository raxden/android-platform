package com.raxdenstudios.platform.consent.ui.consent.view

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.raxdenstudios.commons.android.compose.preview.DevicePreviews
import com.raxdenstudios.platform.ui.theme.PreviewTheme

/**
 * Default picture of the question: a shield with a check mark and a signal arc on each side. It uses a muted colour
 * of the theme, so it does not compete with the buttons. Decorative, so TalkBack skips it.
 */
@Composable
internal fun ConsentIllustration(
    modifier: Modifier = Modifier,
) {
    Image(
        modifier = modifier.size(IllustrationSize),
        imageVector = Shield,
        contentDescription = null,
        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant),
    )
}

private val Shield: ImageVector by lazy {
    ImageVector.Builder(
        name = "ConsentIllustration",
        defaultWidth = IllustrationSize.width,
        defaultHeight = IllustrationSize.height,
        viewportWidth = VIEWPORT_WIDTH,
        viewportHeight = VIEWPORT_HEIGHT,
    )
        .addLine("M60 18l24 9v18c0 15-10 25-24 31c-14-6-24-16-24-31V27z")
        .addLine("M50 46l8 8 14-15")
        .addLine("M27 36a26 26 0 0 0 0 20M93 36a26 26 0 0 1 0 20", alpha = WAVES_ALPHA)
        .build()
}

private fun ImageVector.Builder.addLine(
    pathData: String,
    alpha: Float = 1f,
): ImageVector.Builder = addPath(
    pathData = addPathNodes(pathData),
    stroke = SolidColor(Color.Black),
    strokeAlpha = alpha,
    strokeLineWidth = STROKE_WIDTH,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
)

private val IllustrationSize = DpSize(width = 160.dp, height = 120.dp)
private const val VIEWPORT_WIDTH = 120f
private const val VIEWPORT_HEIGHT = 90f
private const val STROKE_WIDTH = 3f
private const val WAVES_ALPHA = 0.6f

@DevicePreviews
@Composable
private fun ConsentIllustrationPreview() {
    PreviewTheme {
        ConsentIllustration()
    }
}
