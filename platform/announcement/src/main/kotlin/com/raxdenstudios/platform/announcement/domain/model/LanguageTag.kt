package com.raxdenstudios.platform.announcement.domain.model

import java.util.Locale

/**
 * Makes two language tags comparable: the payload and the device may write the same language in different ways.
 *
 * - Case is ignored and `_` is the same as `-` (`pt_BR` is `pt-br`).
 * - Legacy ISO codes equal their new ones (`in` = `id`, `iw` = `he`, `ji` = `yi`): Android still reports some locales
 *   with the old code, and RadioSquare ships Indonesian under `values-in`.
 */
internal object LanguageTag {

    const val SEPARATOR = '-'

    private const val LEGACY_SEPARATOR = '_'

    /** Legacy language code to its current one. */
    private val ALIASES = mapOf(
        "in" to "id",
        "iw" to "he",
        "ji" to "yi",
    )

    /** [tag] in lowercase, with `-` as separator and its language part replaced by its current code. */
    fun normalize(
        tag: String,
    ): String {
        val lowercase = tag.replace(LEGACY_SEPARATOR, SEPARATOR).lowercase(Locale.ROOT)
        val language = lowercase.substringBefore(SEPARATOR)
        val alias = ALIASES[language] ?: return lowercase
        return alias + lowercase.removePrefix(language)
    }

    /** The language part of [tag], normalized (`pt-BR` is `pt`, `in-ID` is `id`). */
    fun languageOf(
        tag: String,
    ): String = normalize(tag).substringBefore(SEPARATOR)
}
