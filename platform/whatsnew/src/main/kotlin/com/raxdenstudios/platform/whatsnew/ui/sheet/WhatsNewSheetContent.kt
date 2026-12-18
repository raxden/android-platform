package com.raxdenstudios.platform.whatsnew.ui.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.raxdenstudios.commons.android.compose.model.StringResource
import com.raxdenstudios.platform.ui.composable.Button
import com.raxdenstudios.platform.ui.composable.Label
import com.raxdenstudios.platform.ui.composable.Spacer
import com.raxdenstudios.platform.ui.theme.Spacing
import com.raxdenstudios.platform.whatsnew.R
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewItem
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewRelease

private val ItemIconContainerSize = 40.dp
private val ItemIconContainerShape = RoundedCornerShape(12.dp)
private val ItemIconSize = 24.dp

/**
 * The inside of the what's new sheet: the title, "Version x.y", one row per item and a full-width button that calls
 * [onClose] with [WhatsNewCloseMethod.BUTTON]. It scrolls only when a large font or a long translation does not fit.
 */
@Composable
internal fun WhatsNewSheetContent(
    release: WhatsNewRelease,
    onClose: (WhatsNewCloseMethod) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(WhatsNewTestTags.SHEET)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xLarge)
            .padding(bottom = Spacing.xLarge),
    ) {
        Label.TitleLarge(
            text = StringResource.ResourceId(R.string.whatsnew_title),
            modifier = Modifier.semantics { heading() },
            fontWeight = FontWeight.SemiBold,
        )
        Spacer.Vertical.Custom(Spacing.xxSmall)
        Label.BodyMedium(
            text = StringResource.ResourceId(R.string.whatsnew_subtitle, listOf(release.shortVersion())),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer.Vertical.Large()
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.large)) {
            release.items.forEach { item -> WhatsNewItemRow(item = item) }
        }
        Spacer.Vertical.Custom(Spacing.xLarge)
        Button.Default(
            text = StringResource.ResourceId(R.string.whatsnew_close),
            onClick = { onClose(WhatsNewCloseMethod.BUTTON) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(WhatsNewTestTags.CLOSE),
        )
    }
}

@Composable
private fun WhatsNewItemRow(
    item: WhatsNewItem,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(WhatsNewTestTags.ITEM)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Box(
            modifier = Modifier
                .size(ItemIconContainerSize)
                .clip(ItemIconContainerShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(item.icon),
                contentDescription = null,
                modifier = Modifier.size(ItemIconSize),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Label.TitleSmall(
                text = StringResource.ResourceId(item.title),
                fontWeight = FontWeight.SemiBold,
            )
            Spacer.Vertical.Custom(Spacing.xxSmall)
            Label.BodyMedium(
                text = StringResource.ResourceId(item.body),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "1.16.0" as "1.16". A version that is not `x.y.z` is shown as it is; the catalog rules reject it anyway. */
private fun WhatsNewRelease.shortVersion(): String =
    AppVersion.parse(version)?.let { parsed -> "${parsed.major}.${parsed.minor}" } ?: version

/** Test tags of the what's new sheet. */
internal object WhatsNewTestTags {
    const val SHEET = "whatsnew_sheet"
    const val ITEM = "whatsnew_item"
    const val CLOSE = "whatsnew_close"
}
