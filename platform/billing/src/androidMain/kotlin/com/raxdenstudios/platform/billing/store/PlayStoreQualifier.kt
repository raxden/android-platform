package com.raxdenstudios.platform.billing.store

import org.koin.core.qualifier.Qualifier
import org.koin.core.qualifier.named

/**
 * Koin qualifier that always resolves the [PremiumStoreGateway] of Google Play, also when the app binds another one as
 * the store of the library. A fake store for debug builds uses it to hand the calls over while it is switched off.
 *
 * ## Usage
 *
 * ```kotlin
 * // In a debug module, loaded after BillingDILibrary and before anything asks for billing
 * single<PremiumStoreGateway> { DebugStoreGateway(play = get(playStoreQualifier), store = get()) }
 * ```
 */
val playStoreQualifier: Qualifier = named("com.raxdenstudios.platform.billing.play")
