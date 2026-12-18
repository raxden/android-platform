package com.raxdenstudios.platform.whatsnew.domain.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/**
 * One piece of news in a [WhatsNewRelease]: an icon, a short title and one or two lines of text.
 *
 * Every value is an app resource, so the text follows the language of the device.
 */
data class WhatsNewItem(
    @param:DrawableRes val icon: Int,
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
)
