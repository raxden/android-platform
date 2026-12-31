package com.raxdenstudios.platform.billing.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Whether a Premium purchase is in progress in this process: from before the purchase sheet opens until the sync that
 * follows it has stored its result. Kept in memory only (a new process has no purchase in progress) and bound as a
 * single instance, so every reader sees the same value.
 *
 * It counts the purchases started and not finished yet, instead of a flag: a second purchase started while one runs
 * (refused by the store at once) must not end the first one's "in progress" when it finishes.
 */
internal interface PurchaseProgressLocalDataSource {

    /** `true` while at least one purchase is in progress; emits at once and on every change, never a [Failure]. */
    fun observePurchaseInProgress(): Flow<Answer<Boolean, Failure>>

    /** A purchase starts. Every call must be followed by one [finishPurchase]. */
    suspend fun startPurchase(): Answer<Unit, Failure>

    /** A purchase started with [startPurchase] has ended, whatever its result. */
    suspend fun finishPurchase(): Answer<Unit, Failure>
}

internal class PurchaseProgressLocalDataSourceImpl : PurchaseProgressLocalDataSource {

    private val purchasesInProgress = MutableStateFlow(0)

    override fun observePurchaseInProgress(): Flow<Answer<Boolean, Failure>> =
        purchasesInProgress.map { count -> count > 0 }
            .distinctUntilChanged()
            .map { isInProgress -> Answer.Success(isInProgress) }

    override suspend fun startPurchase(): Answer<Unit, Failure> {
        purchasesInProgress.update { count -> count + 1 }
        return Answer.Success(Unit)
    }

    override suspend fun finishPurchase(): Answer<Unit, Failure> {
        purchasesInProgress.update { count -> (count - 1).coerceAtLeast(0) }
        return Answer.Success(Unit)
    }
}
