package com.raxdenstudios.platform.announcement.service

import android.app.PendingIntent
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementTargetId

/**
 * Port: what a tap on an announcement opens. The app must bind it. The destination and the target come from an
 * untrusted payload, so the app maps only the ones it knows and opens Home for anything else (an unknown destination,
 * a missing or unknown target).
 */
fun interface AnnouncementDestinationResolver {

    /**
     * The intent a tap on the notification sends, for the payload's [destination] (`home`, `station`…) and optional
     * [targetId]. [campaignId] can be added to the intent to track the open. Use [requestCode] for the
     * `PendingIntent`, with an immutable flag.
     */
    fun contentIntent(
        destination: String,
        targetId: AnnouncementTargetId?,
        campaignId: AnnouncementId,
        requestCode: Int,
    ): PendingIntent
}
