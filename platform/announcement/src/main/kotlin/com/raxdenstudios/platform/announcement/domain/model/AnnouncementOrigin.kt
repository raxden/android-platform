package com.raxdenstudios.platform.announcement.domain.model

/**
 * How an announcement reached the device. A [Broadcast] follows every rule; a [Direct] message is a test sent to one
 * device and skips the delivery window, the one a day limit and the id dedup. Permission, remote switch, user
 * toggle, audience and text still apply to both.
 */
enum class AnnouncementOrigin {

    /** Sent to a topic, a topic condition or a token without `direct: true`: follows every rule. */
    Broadcast,

    /** Sent to one device token with `direct: true`: shows whatever the hour or what was shown before. */
    Direct,
    ;

    companion object {

        private const val TOPIC_PREFIX = "/topics/"

        /**
         * The origin of [message], received from [from] (`RemoteMessage.from`).
         *
         * It is [Direct] only when all three are true: the payload asks for it (`direct: true`,
         * [AnnouncementMessage.isDirectRequested]), the message has no audience ([AnnouncementAudience.Everyone]) and
         * [from] is not a topic (it does not start with `/topics/`). Everything else is a [Broadcast], the safe side:
         * it follows the window, the one a day limit and the id dedup.
         *
         * `from` alone cannot tell one device from many. Proven on a Pixel 8 with FCM HTTP v1 sends on 2026-12-24: a
         * topic send has `from = "/topics/<topic>"`, but a token send and a topic condition send
         * (`'a' in topics || 'b' in topics`) both carry the sender id. So the sender must set `"direct": true` on every
         * single-device send, and never on a send to many devices.
         */
        fun of(
            from: String?,
            message: AnnouncementMessage,
        ): AnnouncementOrigin {
            val isFromTopic = from?.startsWith(TOPIC_PREFIX) == true
            val isDirect = message.isDirectRequested &&
                message.audience == AnnouncementAudience.Everyone &&
                !isFromTopic
            return if (isDirect) Direct else Broadcast
        }
    }
}
