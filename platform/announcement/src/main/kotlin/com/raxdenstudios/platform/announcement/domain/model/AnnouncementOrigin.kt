package com.raxdenstudios.platform.announcement.domain.model

/**
 * How an announcement reached the device. A [Broadcast] goes to every subscriber of a topic and follows every rule;
 * a [Direct] message is sent to one device (to test a campaign) and skips the delivery window, the one a day limit
 * and the id dedup. Permission, remote switch, user toggle, audience and text still apply to both.
 */
enum class AnnouncementOrigin {

    /** Sent to a topic (or a topic condition): reaches many devices. */
    Broadcast,

    /** Sent to one device token: shows whatever the hour or what was shown before. */
    Direct,
    ;

    companion object {

        private const val TOPIC_PREFIX = "/topics/"

        /**
         * The origin of [message], received from [from] (`RemoteMessage.from`).
         *
         * It is [Direct] when the sender is not a topic (`from` is set and does not start with `/topics/`) or the
         * payload asks for it (`direct: true`, [AnnouncementMessage.isDirectRequested]), and the message has no
         * audience. A message with an [AnnouncementAudience] other than [AnnouncementAudience.Everyone] is always a
         * [Broadcast]: it targets many devices, so a mistaken `direct` must not bypass the limits for all of them.
         *
         * Note: any `from` that is not a topic counts as direct when the message has no audience, so send to many
         * devices only through a topic (`"topic"` in the FCM request). The `from` of a topic condition send
         * (`'a' in topics || 'b' in topics`) and of other sends to many devices (a Firebase console campaign) is still
         * to be proven on a device, in the RadioSquare plan.
         */
        fun of(
            from: String?,
            message: AnnouncementMessage,
        ): AnnouncementOrigin {
            val isFromDevice = from != null && !from.startsWith(TOPIC_PREFIX)
            val isDirect = (isFromDevice || message.isDirectRequested) &&
                message.audience == AnnouncementAudience.Everyone
            return if (isDirect) Direct else Broadcast
        }
    }
}
