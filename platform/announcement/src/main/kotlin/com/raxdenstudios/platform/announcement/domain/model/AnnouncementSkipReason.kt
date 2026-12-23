package com.raxdenstudios.platform.announcement.domain.model

/**
 * Why an announcement message showed nothing. The keys are the ones SquareBits already reports, so the analytics of
 * every app stay comparable.
 *
 * @property key Stable lowercase name for analytics (`reason` of `notification_skipped`).
 */
enum class AnnouncementSkipReason(
    val key: String,
) {

    /** A broadcast arrived outside 09:00–20:59 local time. */
    OutsideDeliveryWindow("outside_delivery_window"),

    /** A broadcast announcement was already shown today (local day). */
    AlreadyShownToday("already_shown_today"),

    /** A broadcast with this id was already shown on this device. */
    AlreadyShownId("already_shown_id"),

    /** The app cannot post notifications (permission denied or notifications turned off). */
    PermissionDenied("permission_denied"),

    /** What the decision reads could not be loaded in time, or posting failed. */
    Unavailable("unavailable"),

    /** The app's extra rule leaves the day to another notification (SquareBits: a reminder still due). */
    DeferredToReminder("deferred_to_reminder"),

    /** The user turned announcements off in the app settings. */
    TurnedOff("turned_off"),

    /** Announcements are turned off remotely (the remote switch, `AnnouncementsEnabledProvider`). */
    DisabledRemotely("disabled_remotely"),

    /** The announcement has no title and body in the device language nor in English. */
    MissingText("missing_text"),

    /** The announcement payload has no valid `id`, or an `audience` that cannot be read. */
    InvalidPayload("invalid_payload"),

    /** The device is not in the `audience` of the announcement (its first app language or its app version). */
    NotInAudience("not_in_audience"),
}
