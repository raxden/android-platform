package com.raxdenstudios.platform.billing.testing

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumOffer
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.store.PremiumStoreGateway
import com.raxdenstudios.platform.billing.store.StorePurchase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** A store in memory. Each answer can be replaced, also by a block that suspends. */
internal class FakePremiumStoreGateway : PremiumStoreGateway {

    val isAvailable = MutableStateFlow(true)
    val updates = MutableSharedFlow<Answer<Unit, Failure>>(extraBufferCapacity = 1)
    var offers: Answer<List<PremiumOffer>, Failure> = Answer.Failure(BillingFailure.Unavailable("no offers"))
    var onLaunchPurchase: suspend (ProductId) -> Answer<Unit, Failure> = { Answer.Success(Unit) }
    var onQueryPurchases: suspend () -> Answer<List<StorePurchase>, Failure> = { Answer.Success(emptyList()) }
    var acknowledgeAnswer: Answer<Unit, Failure> = Answer.Success(Unit)
    val acknowledged = mutableListOf<PurchaseToken>()

    fun lists(
        vararg purchases: StorePurchase,
    ) {
        onQueryPurchases = { Answer.Success(purchases.toList()) }
    }

    override fun observeAvailability(): Flow<Answer<Boolean, Failure>> = isAvailable.map { Answer.Success(it) }

    override fun observePurchaseUpdates(): Flow<Answer<Unit, Failure>> = updates

    override suspend fun queryOffers(): Answer<List<PremiumOffer>, Failure> = offers

    override suspend fun launchPurchase(
        productId: ProductId,
    ): Answer<Unit, Failure> = onLaunchPurchase(productId)

    override suspend fun queryPurchases(): Answer<List<StorePurchase>, Failure> = onQueryPurchases()

    override suspend fun acknowledgePurchase(
        token: PurchaseToken,
    ): Answer<Unit, Failure> {
        acknowledged += token
        return acknowledgeAnswer
    }
}
