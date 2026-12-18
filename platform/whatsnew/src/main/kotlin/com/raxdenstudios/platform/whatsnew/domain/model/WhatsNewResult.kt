package com.raxdenstudios.platform.whatsnew.domain.model

/**
 * What [com.raxdenstudios.platform.whatsnew.domain.LaunchWhatsNewUseCase] did, so the caller can skip its other
 * prompts in a session where the sheet was shown.
 *
 * @property isShown True when the sheet was shown and the user closed it.
 * @property version The version of the news shown (`WhatsNewRelease.version`, such as `"1.16.0"`); null when nothing
 * was shown.
 */
data class WhatsNewResult(
    val isShown: Boolean,
    val version: String?,
)
