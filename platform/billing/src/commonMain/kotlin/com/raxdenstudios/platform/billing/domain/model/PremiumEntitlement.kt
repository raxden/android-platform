package com.raxdenstudios.platform.billing.domain.model

/**
 * The last Premium state confirmed by the store, kept on the device so Premium works offline.
 *
 * @property token The purchase it comes from; `null` when nothing is owned or pending.
 * @property updatedAtMillis When it was stored (epoch millis); `0` when it was never stored.
 * @property purchasedAtMillis When the earliest paid purchase was made, as the store says (epoch millis). `null` when
 * nothing is owned or pending, when the store gave no time, and in an entitlement stored by an app version that did
 * not keep it, until the next sync.
 */
internal data class PremiumEntitlement(
    val status: Status,
    val token: PurchaseToken?,
    val updatedAtMillis: Long,
    val purchasedAtMillis: Long? = null,
) {

    /** The names are written on the device: never rename them. */
    enum class Status {
        NotOwned,
        Pending,
        Owned,
    }

    companion object {

        /** Nothing stored yet: Premium is not owned. */
        val default = PremiumEntitlement(status = Status.NotOwned, token = null, updatedAtMillis = 0L)
    }
}
