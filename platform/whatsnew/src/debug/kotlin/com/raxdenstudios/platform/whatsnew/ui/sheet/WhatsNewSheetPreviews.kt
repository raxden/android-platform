package com.raxdenstudios.platform.whatsnew.ui.sheet

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.raxdenstudios.commons.android.compose.preview.DevicePreviews
import com.raxdenstudios.platform.ui.theme.PreviewTheme
import com.raxdenstudios.platform.whatsnew.R
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewItem
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewRelease

/**
 * Sample releases of the previews and the screenshot tests. Their texts and icons live in `src/debug/res`, with long
 * German texts in `values-de`, so they never reach a release build.
 */
internal object WhatsNewSheetSamples {

    private val alarm = WhatsNewItem(
        icon = R.drawable.whatsnew_sample_ic_alarm,
        title = R.string.whatsnew_sample_alarm_title,
        body = R.string.whatsnew_sample_alarm_body,
    )
    private val podcasts = WhatsNewItem(
        icon = R.drawable.whatsnew_sample_ic_mic,
        title = R.string.whatsnew_sample_podcasts_title,
        body = R.string.whatsnew_sample_podcasts_body,
    )
    private val favourites = WhatsNewItem(
        icon = R.drawable.whatsnew_sample_ic_star,
        title = R.string.whatsnew_sample_favourites_title,
        body = R.string.whatsnew_sample_favourites_body,
    )
    private val faster = WhatsNewItem(
        icon = R.drawable.whatsnew_sample_ic_bolt,
        title = R.string.whatsnew_sample_faster_title,
        body = R.string.whatsnew_sample_faster_body,
    )

    /** The smallest release: one item. */
    val oneItem = WhatsNewRelease(version = "1.16.0", items = listOf(alarm))

    /** The largest release: four items, the most the catalog allows. */
    val fourItems = WhatsNewRelease(version = "1.16.0", items = listOf(alarm, podcasts, favourites, faster))
}

/** [WhatsNewSheetContent] on the sheet's container color, in the light or dark scheme of the preview. */
@Composable
private fun WhatsNewSheetPreview(
    release: WhatsNewRelease,
) {
    PreviewTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            WhatsNewSheetContent(release = release, onClose = {})
        }
    }
}

@DevicePreviews
@Composable
private fun WhatsNewSheetOneItemPreview() {
    WhatsNewSheetPreview(release = WhatsNewSheetSamples.oneItem)
}

@DevicePreviews
@Composable
private fun WhatsNewSheetFourItemsPreview() {
    WhatsNewSheetPreview(release = WhatsNewSheetSamples.fourItems)
}

@Preview(name = "long German", showBackground = true, locale = "de")
@Composable
private fun WhatsNewSheetLongGermanPreview() {
    WhatsNewSheetPreview(release = WhatsNewSheetSamples.fourItems)
}

@Preview(name = "font scale 1.3", showBackground = true, fontScale = 1.3f)
@Composable
private fun WhatsNewSheetLargeFontPreview() {
    WhatsNewSheetPreview(release = WhatsNewSheetSamples.fourItems)
}
