package com.raxdenstudios.platform.whatsnew.domain.model

/**
 * The news of one app version.
 *
 * @property version The `versionName` of the release in `x.y.z` form, such as `"1.16.0"`.
 * A suffix is not allowed here, but the installed version may have one (`"1.16.0-debug"`).
 * @property items The news to show, from 1 to 4 items, in the order they appear in the sheet.
 */
data class WhatsNewRelease(
    val version: String,
    val items: List<WhatsNewItem>,
)
