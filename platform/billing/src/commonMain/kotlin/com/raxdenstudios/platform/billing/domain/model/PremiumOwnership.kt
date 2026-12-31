package com.raxdenstudios.platform.billing.domain.model

/**
 * Whether the user owns Premium right now and, when they do, since when.
 *
 * @property purchasedAtMillis The time the store gives for the purchase (epoch millis); with several paid purchases,
 * the earliest one. `null` when Premium is not owned, or while the time is not known yet: Premium stored by an app
 * version that did not keep it, until the next sync with the store.
 */
data class PremiumOwnership(
    val isOwned: Boolean,
    val purchasedAtMillis: Long? = null,
) {

    companion object {

        /** Premium is not owned. */
        val NotOwned = PremiumOwnership(isOwned = false)
    }
}
