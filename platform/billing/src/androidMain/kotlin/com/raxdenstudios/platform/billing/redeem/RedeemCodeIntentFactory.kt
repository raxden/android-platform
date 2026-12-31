package com.raxdenstudios.platform.billing.redeem

import android.content.Intent
import android.net.Uri

/**
 * Builds the intent that opens the "Redeem code" flow of Google Play (`https://play.google.com/redeem`), where the user
 * types a promo code made in Play Console (Promotions). The Play Store app handles the link, or the browser when it is
 * missing. A code for a Premium product becomes a normal purchase of the account: the app picks it up with its usual
 * syncs (`SyncPurchasesUseCase`, when the app comes back to the foreground and on every purchase update).
 */
interface RedeemCodeIntentFactory {

    /**
     * The redeem flow, with [code] already typed in when given. With no code (`null` or blank) the link has no `code`
     * parameter, so the user types it in Google Play.
     */
    fun build(
        code: String? = null,
    ): Intent
}

internal class RedeemCodeIntentFactoryImpl : RedeemCodeIntentFactory {

    override fun build(
        code: String?,
    ): Intent = Intent(Intent.ACTION_VIEW, buildRedeemUri(code))

    private fun buildRedeemUri(
        code: String?,
    ): Uri = Uri.parse(REDEEM_URL)
        .buildUpon()
        .apply { if (!code.isNullOrBlank()) appendQueryParameter(CODE_PARAMETER, code) }
        .build()

    private companion object {
        const val REDEEM_URL = "https://play.google.com/redeem"
        const val CODE_PARAMETER = "code"
    }
}
