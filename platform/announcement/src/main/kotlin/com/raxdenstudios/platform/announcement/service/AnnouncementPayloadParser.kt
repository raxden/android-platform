package com.raxdenstudios.platform.announcement.service

import com.raxdenstudios.platform.announcement.domain.model.AnnouncementAudience
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementMessage
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementTargetId
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads the payload of an announcement message (the JSON string in `data.payload`). Everything in it is untrusted, so
 * it is checked and bounded here:
 *
 * - `id` must be 1 to 40 letters, digits, `_` or `-` ([AnnouncementId.of]); otherwise the whole message is invalid.
 * - `destination` is kept as sent; missing or not a string becomes `home`. The app's destination
 *   resolver decides what it opens.
 * - `target_id` is optional; when it is not a valid [AnnouncementTargetId] it is dropped and the message stays valid.
 * - `titles` and `bodies` are objects of language tag (`en`, `pt-BR`…) to text. Keys that are not a language tag and
 *   values that are not a non-blank string are dropped, at most 20 languages are kept, control characters
 *   become spaces, the text is trimmed and cut to 80 (title) or 240 (body) characters with an ellipsis.
 *   A missing text is not an error here: the decision skips the message when the device language and English both lack
 *   it.
 * - `audience` is optional ([AnnouncementAudience.Everyone] when missing). When present it must be an object; its
 *   unknown keys are ignored and each of its parts is optional, but a part that is present must be valid, or the whole
 *   message is invalid (a targeted message that cannot be read must never reach everyone): `languages` a non-empty
 *   list of language tags, `min_version_code` and `max_version_code` positive whole numbers with the minimum not
 *   above the maximum.
 * - `direct` is optional; only the JSON boolean `true` requests a direct message
 *   ([AnnouncementMessage.isDirectRequested]). Any other value, the string `"true"` included, does not.
 *
 * Public so the apps' debug receivers can run a payload through the real pipeline.
 */
interface AnnouncementPayloadParser {

    /** The announcement in [json], or `null` when it has no valid `id` or its `audience` is not valid. */
    fun parse(
        json: JSONObject,
    ): AnnouncementMessage?
}

internal class AnnouncementPayloadParserImpl : AnnouncementPayloadParser {

    override fun parse(
        json: JSONObject,
    ): AnnouncementMessage? {
        val id = AnnouncementId.of(json.opt(ID_KEY) as? String)
        val audience = audienceOf(json)
        if (id == null || audience == null) return null
        return AnnouncementMessage(
            id = id,
            destination = json.opt(DESTINATION_KEY) as? String ?: DEFAULT_DESTINATION,
            targetId = AnnouncementTargetId.of(json.opt(TARGET_ID_KEY) as? String),
            titles = textsOf(json.optJSONObject(TITLES_KEY), MAX_TITLE_LENGTH),
            bodies = textsOf(json.optJSONObject(BODIES_KEY), MAX_BODY_LENGTH),
            audience = audience,
            isDirectRequested = isDirectRequested(json),
        )
    }

    /**
     * Whether [json] has `direct` set to the JSON boolean `true`. `JSONObject.optBoolean` would also accept the string
     * `"true"`, so the raw value is compared instead.
     */
    private fun isDirectRequested(
        json: JSONObject,
    ): Boolean = json.opt(DIRECT_KEY) == true

    /** The audience of [json]; `null` when it is present but not valid. */
    private fun audienceOf(
        json: JSONObject,
    ): AnnouncementAudience? = if (json.has(AUDIENCE_KEY)) {
        (json.opt(AUDIENCE_KEY) as? JSONObject)?.let(::toAudience)
    } else {
        AnnouncementAudience.Everyone
    }

    /** The audience in the `audience` object [audience]; `null` when one of its parts is not valid. */
    private fun toAudience(
        audience: JSONObject,
    ): AnnouncementAudience? {
        val languages = optionalPart(audience, LANGUAGES_KEY, ::languagesOf)
        val min = optionalPart(audience, MIN_VERSION_CODE_KEY, ::versionCodeOf)
        val max = optionalPart(audience, MAX_VERSION_CODE_KEY, ::versionCodeOf)
        if (languages == null || min == null || max == null || !isOrdered(min.value, max.value)) return null
        return AnnouncementAudience(
            languages = languages.value,
            minVersionCode = min.value,
            maxVersionCode = max.value,
        )
    }

    private fun isOrdered(
        min: Long?,
        max: Long?,
    ): Boolean = min == null || max == null || min <= max

    /**
     * The part [key] of [audience] read with [read]: an empty [Part] when it is missing, `null` when it is present but
     * [read] cannot read it.
     */
    private fun <T : Any> optionalPart(
        audience: JSONObject,
        key: String,
        read: (Any?) -> T?,
    ): Part<T>? {
        if (!audience.has(key)) return Part(null)
        return read(audience.opt(key))?.let { value -> Part(value) }
    }

    /** A non-empty list of valid language tags, else `null`. */
    private fun languagesOf(
        value: Any?,
    ): List<String>? {
        val array = value as? JSONArray ?: return null
        val tags = (0 until array.length()).map { index -> array.opt(index) as? String }
        return tags.filterNotNull()
            .takeIf { valid -> valid.isNotEmpty() && valid.size == tags.size && valid.all(LANGUAGE_TAG::matches) }
    }

    /** A positive whole number, else `null`. */
    private fun versionCodeOf(
        value: Any?,
    ): Long? = when (value) {
        is Int -> value.toLong()
        is Long -> value
        else -> null
    }?.takeIf { versionCode -> versionCode > 0 }

    /** An optional part of the audience that was read: [value] is `null` when the payload does not have it. */
    private class Part<T : Any>(
        val value: T?,
    )

    private fun textsOf(
        json: JSONObject?,
        maxLength: Int,
    ): Map<String, String> {
        if (json == null) return emptyMap()
        return json.keys().asSequence()
            .filter(LANGUAGE_TAG::matches)
            .mapNotNull { tag -> (json.opt(tag) as? String)?.let { text -> tag to toCleanText(text, maxLength) } }
            .filter { (_, text) -> text.isNotEmpty() }
            .take(MAX_LANGUAGES)
            .toMap()
    }

    private fun toCleanText(
        text: String,
        maxLength: Int,
    ): String {
        val clean = text.replace(CONTROL_CHARACTERS, " ").trim()
        if (clean.length <= maxLength) return clean
        val cut = clean.take(maxLength - ELLIPSIS.length)
        val whole = if (cut.last().isHighSurrogate()) cut.dropLast(1) else cut
        return whole.trimEnd() + ELLIPSIS
    }

    companion object {
        const val ID_KEY = "id"
        const val DESTINATION_KEY = "destination"
        const val TARGET_ID_KEY = "target_id"
        const val TITLES_KEY = "titles"
        const val BODIES_KEY = "bodies"
        const val AUDIENCE_KEY = "audience"
        const val LANGUAGES_KEY = "languages"
        const val MIN_VERSION_CODE_KEY = "min_version_code"
        const val MAX_VERSION_CODE_KEY = "max_version_code"
        const val DIRECT_KEY = "direct"

        /** Destination used when the payload has none, or not a string. */
        const val DEFAULT_DESTINATION = "home"

        /** Longest title kept, in UTF-16 characters (the collapsed notification shows about 40). */
        const val MAX_TITLE_LENGTH = 80

        /** Longest body kept, in UTF-16 characters (the expanded notification shows it whole). */
        const val MAX_BODY_LENGTH = 240

        /** Most languages kept per text. */
        const val MAX_LANGUAGES = 20

        private const val ELLIPSIS = "…"
        private val LANGUAGE_TAG = Regex("[A-Za-z]{2,3}([-_][A-Za-z0-9]{2,8})?")

        /**
         * Characters that become spaces: controls (C0 and C1), format characters (bidi overrides and isolates,
         * zero-width spaces, BOM, soft hyphen) and the line and paragraph separators U+2028/U+2029. The zero-width
         * joiner U+200D is kept, as it joins emoji sequences.
         */
        private val CONTROL_CHARACTERS = Regex("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}&&[^\\u200D]]")
    }
}
