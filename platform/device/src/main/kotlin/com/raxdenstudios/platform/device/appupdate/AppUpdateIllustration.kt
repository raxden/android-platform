package com.raxdenstudios.platform.device.appupdate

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
 * Default picture of the required update screen: an arrow pointing up inside a circle. It uses a muted colour of the
 * theme, so it does not compete with the button. Decorative, so TalkBack skips it.
 */
@Composable
internal fun AppUpdateIllustration(
    modifier: Modifier = Modifier,
) {
    Image(
        modifier = modifier.size(IllustrationSize),
        imageVector = ArrowUp,
        contentDescription = null,
        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant),
    )
}

private val ArrowUp: ImageVector by lazy {
    ImageVector.Builder(
        name = "AppUpdateIllustration",
        defaultWidth = IllustrationSize.width,
        defaultHeight = IllustrationSize.height,
        viewportWidth = VIEWPORT_WIDTH,
        viewportHeight = VIEWPORT_HEIGHT,
    )
        .addLine("M33 45a27 27 0 1 0 54 0a27 27 0 1 0-54 0")
        .addLine("M60 58V33M49 44l11-11 11 11")
        .addLine("M22 32a40 40 0 0 0 0 26M98 32a40 40 0 0 1 0 26", alpha = WAVES_ALPHA)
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
private fun AppUpdateIllustrationPreview() {
    PreviewTheme {
        AppUpdateIllustration()
    }
}
