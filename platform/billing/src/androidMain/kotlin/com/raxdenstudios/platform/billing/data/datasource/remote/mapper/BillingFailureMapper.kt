package com.raxdenstudios.platform.billing.data.datasource.remote.mapper

import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.raxdenstudios.platform.billing.domain.model.BillingFailure

/**
 * Maps a Play Billing response code that is not `OK` to a [BillingFailure]. [operation] names the call for the log
 * message, which also carries Play's debug message.
 */
internal interface BillingFailureMapper {

    fun toFailure(
        responseCode: Int,
        debugMessage: String,
        operation: String,
    ): BillingFailure
}

internal class BillingFailureMapperImpl : BillingFailureMapper {

    @Suppress("DEPRECATION") // SERVICE_TIMEOUT is deprecated but older Play Store versions can still return it.
    override fun toFailure(
        responseCode: Int,
        debugMessage: String,
        operation: String,
    ): BillingFailure {
        val message = "$operation failed with code $responseCode: $debugMessage"
        return when (responseCode) {
            BillingResponseCode.BILLING_UNAVAILABLE,
            BillingResponseCode.FEATURE_NOT_SUPPORTED,
            BillingResponseCode.ITEM_UNAVAILABLE,
            -> BillingFailure.Unavailable(message)

            BillingResponseCode.USER_CANCELED -> BillingFailure.UserCancelled(message)

            BillingResponseCode.ITEM_ALREADY_OWNED -> BillingFailure.AlreadyOwned(message)

            BillingResponseCode.NETWORK_ERROR -> BillingFailure.Network(message)

            BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingResponseCode.SERVICE_DISCONNECTED,
            BillingResponseCode.SERVICE_TIMEOUT,
            -> BillingFailure.ServiceUnavailable(message)

            else -> BillingFailure.Unknown(code = responseCode, message = message)
        }
    }
}
