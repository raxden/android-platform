package com.raxdenstudios.platform.announcement.domain.model

/**
 * The devices an announcement is for (`audience` in the payload), already checked by the payload parser. Each part
 * is optional: a part that is `null` does not filter. A device must match every part that is set ([matches]). A
 * message with an audience is always a broadcast ([AnnouncementOrigin.of]).
 *
 * @property languages Language tags (`es`, `pt-BR`); `null` for every language, never empty.
 * @property minVersionCode Lowest app version code it is for, inclusive; `null` for no lower bound.
 * @property maxVersionCode Highest app version code it is for, inclusive; `null` for no upper bound. Never below
 * [minVersionCode].
 */
data class AnnouncementAudience(
    val languages: List<String>? = null,
    val minVersionCode: Long? = null,
    val maxVersionCode: Long? = null,
) {

    /**
     * Whether a device whose first app language is [languageTag] (`null` when it has none) and whose app has
     * [versionCode] is in this audience. A [versionCode] that could not be read (`null`) is outside any audience with
     * a version bound. A language with a region (`pt-BR`) matches only that tag; a language without one (`pt`)
     * matches any region of it (`pt-BR`, `pt-PT`, `pt`). Tags are compared through [LanguageTag.normalize]: case is
     * ignored, `-` and `_` are the same and legacy codes equal their new ones (`id` matches `in`).
     */
    fun matches(
        languageTag: String?,
        versionCode: Long?,
    ): Boolean = matchesLanguage(languageTag) && matchesVersion(versionCode)

    private fun matchesLanguage(
        languageTag: String?,
    ): Boolean {
        val audienceTags = languages ?: return true
        val deviceTag = languageTag?.let(LanguageTag::normalize)
        return deviceTag != null && audienceTags.any { tag -> matchesTag(LanguageTag.normalize(tag), deviceTag) }
    }

    /** A tag with a region matches only the same tag; a tag without one matches any region of its language. */
    private fun matchesTag(
        audienceTag: String,
        deviceTag: String,
    ): Boolean = if (audienceTag.contains(LanguageTag.SEPARATOR)) {
        audienceTag == deviceTag
    } else {
        audienceTag == deviceTag.substringBefore(LanguageTag.SEPARATOR)
    }

    private fun matchesVersion(
        versionCode: Long?,
    ): Boolean {
        if (minVersionCode == null && maxVersionCode == null) return true
        val isAboveMin = minVersionCode == null || (versionCode != null && versionCode >= minVersionCode)
        val isBelowMax = maxVersionCode == null || (versionCode != null && versionCode <= maxVersionCode)
        return isAboveMin && isBelowMax
    }

    companion object {

        /** No filter: every device. */
        val Everyone = AnnouncementAudience()
    }
}
