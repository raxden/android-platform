package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.coroutines.MutexSuspendLock
import com.raxdenstudios.commons.coroutines.SuspendLock

/**
 * The one lock of the process that serialises the Premium syncs ([SyncPurchasesUseCase]). An object, so every instance
 * of the use case (bound as a factory) shares it. Not reentrant: never take it from inside a sync.
 */
internal object PremiumSyncLock : SuspendLock by MutexSuspendLock()
