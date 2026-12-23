package com.raxdenstudios.platform.announcement.domain.model

/**
 * An announcement as it arrives from the server, already checked by the payload parser: a valid [id], the raw
 * [destination] key and its text in each language it was sent in, trimmed and cut to the length limits. The text of
 * the device language is picked when it is shown ([AnnouncementText.pick]).
 *
 * @property id The campaign it belongs to, reported to analytics and remembered once shown.
 * @property destination The screen a tap opens, as sent (`home`, `station`…). The app's destination resolver maps it
 * and opens Home when it does not know it.
 * @property targetId The item inside [destination] a tap opens; `null` when the payload has none or it is not valid.
 * @property titles Title per language tag as sent (`en`, `es`, `pt-BR`…).
 * @property bodies Body per language tag as sent.
 * @property audience The devices it is for; [AnnouncementAudience.Everyone] when the payload has no `audience`.
 * @property isDirectRequested Whether the payload has `direct: true`, set by the sender only on sends to one device.
 * It is a request, not the answer: [AnnouncementOrigin.of] decides the origin.
 */
data class AnnouncementMessage(
    val id: AnnouncementId,
    val destination: String,
    val targetId: AnnouncementTargetId?,
    val titles: Map<String, String>,
    val bodies: Map<String, String>,
    val audience: AnnouncementAudience = AnnouncementAudience.Everyone,
    val isDirectRequested: Boolean = false,
)
