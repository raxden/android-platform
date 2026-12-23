package com.raxdenstudios.platform.announcement.domain.model

/** The title and body of an announcement in one language. */
internal data class AnnouncementText(
    val title: String,
    val body: String,
) {

    companion object {

        /** Language every announcement should carry, used when the device language is missing. */
        const val FALLBACK_LANGUAGE = "en"

        /**
         * The text of [message] for the first of [languageTags] (the device languages, preferred first) it was sent
         * in, else in [FALLBACK_LANGUAGE]; `null` when neither has both a title and a body. A tag matches a key of the
         * same tag (`pt-BR`), then of the same language (`ca-ES` takes `ca`, `pt` takes `pt-BR`). Tags are compared
         * through [LanguageTag.normalize]: case is ignored, `-` and `_` are the same and legacy codes equal their new
         * ones (`in` takes `id`). Title and body always come from the same key, so they never mix two languages.
         */
        fun pick(
            message: AnnouncementMessage,
            languageTags: List<String>,
        ): AnnouncementText? {
            val keys = message.titles.keys.filter { key -> message.bodies.containsKey(key) }
            val key = (languageTags + FALLBACK_LANGUAGE).firstNotNullOfOrNull { tag -> matchingKey(keys, tag) }
                ?: return null
            return AnnouncementText(
                title = message.titles.getValue(key),
                body = message.bodies.getValue(key),
            )
        }

        private fun matchingKey(
            keys: List<String>,
            tag: String,
        ): String? = keys.firstOrNull { key -> LanguageTag.normalize(key) == LanguageTag.normalize(tag) }
            ?: keys.firstOrNull { key -> LanguageTag.languageOf(key) == LanguageTag.languageOf(tag) }
    }
}
