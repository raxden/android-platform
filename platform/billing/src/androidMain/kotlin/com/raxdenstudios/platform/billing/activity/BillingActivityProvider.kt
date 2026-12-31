package com.raxdenstudios.platform.billing.activity

import androidx.activity.ComponentActivity

/** The activity on screen, to open the Play purchase sheet from; `null` while the app is in the background. */
internal interface BillingActivityProvider {

    fun foregroundActivity(): ComponentActivity?
}
