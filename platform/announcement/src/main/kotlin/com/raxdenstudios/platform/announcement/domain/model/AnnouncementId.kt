package com.raxdenstudios.platform.announcement.domain.model

/**
 * The id of an announcement campaign, as sent in the payload (`id`): 1 to [MAX_LENGTH] letters, digits, `_` or `-`.
 * It is reported to analytics (`campaign_id`) and remembered once a broadcast is shown, so the same campaign is never
 * shown twice.
 */
@JvmInline
value class AnnouncementId(
    val value: String,
) {

    companion object {

        const val MAX_LENGTH = 40

        private val PATTERN = Regex("[A-Za-z0-9_-]{1,$MAX_LENGTH}")

        /** The id of [value], or `null` when it is missing or not a valid id. */
        fun of(
            value: String?,
        ): AnnouncementId? = value?.takeIf(PATTERN::matches)?.let(::AnnouncementId)
    }
}

/**
 * The item a tap opens inside the announcement destination, as sent in the payload (`target_id`): a station, a
 * podcast or an episode id, for example. 1 to [MAX_LENGTH] letters, digits, `_`, `.`, `:` or `-`. Only the app's
 * destination resolver reads it; an unknown target opens Home.
 */
@JvmInline
value class AnnouncementTargetId(
    val value: String,
) {

    companion object {

        const val MAX_LENGTH = 100

        private val PATTERN = Regex("[A-Za-z0-9_.:-]{1,$MAX_LENGTH}")

        /** The target id of [value], or `null` when it is missing or not a valid target id. */
        fun of(
            value: String?,
        ): AnnouncementTargetId? = value?.takeIf(PATTERN::matches)?.let(::AnnouncementTargetId)
    }
}
