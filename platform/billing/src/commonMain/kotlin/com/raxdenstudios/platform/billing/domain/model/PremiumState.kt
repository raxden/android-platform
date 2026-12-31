package com.raxdenstudios.platform.billing.domain.model

/**
 * Whether the user owns Premium, with any of the products of the app, as the store last confirmed it. Going from
 * [Owned] to [NotOwned] (or [Unavailable]) means that a sync found the purchase gone: refunded, revoked or charged
 * back.
 */
enum class PremiumState {

    /** No Premium purchase. The offer can be shown. */
    NotOwned,

    /** A purchase was made but is not paid yet (cash, slow payment method). It does not grant Premium. */
    Pending,

    /** Premium is owned and granted. Kept on the device, so it also holds offline. */
    Owned,

    /** The store cannot be used on this device (no Play Store, billing not supported) and Premium is not owned. */
    Unavailable,
}
