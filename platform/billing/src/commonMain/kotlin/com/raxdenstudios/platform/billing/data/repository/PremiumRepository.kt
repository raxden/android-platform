package com.raxdenstudios.platform.billing.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.onCoFailure
import com.raxdenstudios.commons.coroutines.ext.onCoSuccess
import com.raxdenstudios.platform.billing.data.datasource.local.BillingIssueLocalDataSource
import com.raxdenstudios.platform.billing.data.datasource.local.EntitlementLocalDataSource
import com.raxdenstudios.platform.billing.data.datasource.local.PurchaseProgressLocalDataSource
import com.raxdenstudios.platform.billing.domain.model.BillingIssue
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PremiumOffer
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.store.PremiumStoreGateway
import com.raxdenstudios.platform.billing.store.StorePurchase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlin.time.Clock

/**
 * Premium: the entitlement stored on the device ([EntitlementLocalDataSource], the source of truth the app reads), the
 * store that confirms it ([PremiumStoreGateway]), whether a purchase is in progress in this process
 * ([PurchaseProgressLocalDataSource]) and the issues met on the way ([BillingIssueLocalDataSource]). Which purchase
 * grants what is decided by the use cases.
 */
internal interface PremiumRepository {

    /** The stored entitlement; emits at once and after every change. */
    fun observeEntitlement(): Flow<Answer<PremiumEntitlement, Failure>>

    /** The entitlement stored right now. */
    suspend fun getEntitlement(): Answer<PremiumEntitlement, Failure>

    /** Whether the store can be used on this device; emits at once and on every change. */
    fun observeBillingAvailability(): Flow<Answer<Boolean, Failure>>

    /** Emits when the store reports a change outside a purchase flow started by [purchasePremium]. */
    fun observePurchaseUpdates(): Flow<Answer<Unit, Failure>>

    /** The issues met by [getPurchases] and [acknowledgePurchase]. */
    fun observeBillingIssues(): Flow<Answer<BillingIssue, Failure>>

    /** The price of every Premium product the store knows, in the store country of the user. */
    suspend fun getPremiumOffers(): Answer<List<PremiumOffer>, Failure>

    /** Opens the purchase sheet of [productId]; a success means that the store took the order. */
    suspend fun purchasePremium(
        productId: ProductId,
    ): Answer<Unit, Failure>

    /** The purchases of the account with their verdict; each one rejected or not judged is reported as an issue. */
    suspend fun getPurchases(): Answer<List<StorePurchase>, Failure>

    /** Acknowledges the purchase [token] in the store, so it is not refunded; a failure is reported as an issue. */
    suspend fun acknowledgePurchase(
        token: PurchaseToken,
    ): Answer<Unit, Failure>

    /** Stores [status] for the purchase [token] made at [purchasedAtMillis], stamped with the current time. */
    suspend fun saveEntitlement(
        status: PremiumEntitlement.Status,
        token: PurchaseToken?,
        purchasedAtMillis: Long?,
    ): Answer<Unit, Failure>

    /** `true` while a purchase is in progress in this process; emits at once and on every change. */
    fun observePurchaseInProgress(): Flow<Answer<Boolean, Failure>>

    /** A purchase starts; it stays in progress until [finishPurchase]. */
    suspend fun startPurchase(): Answer<Unit, Failure>

    /** The purchase started with [startPurchase] has ended, whatever its result. */
    suspend fun finishPurchase(): Answer<Unit, Failure>
}

internal class PremiumRepositoryImpl(
    private val entitlementLocalDataSource: EntitlementLocalDataSource,
    private val purchaseProgressLocalDataSource: PurchaseProgressLocalDataSource,
    private val billingIssueLocalDataSource: BillingIssueLocalDataSource,
    private val storeGateway: PremiumStoreGateway,
    private val clock: Clock,
) : PremiumRepository {

    override fun observeEntitlement(): Flow<Answer<PremiumEntitlement, Failure>> =
        entitlementLocalDataSource.observeEntitlement()

    override suspend fun getEntitlement(): Answer<PremiumEntitlement, Failure> =
        entitlementLocalDataSource.getEntitlement()

    override fun observeBillingAvailability(): Flow<Answer<Boolean, Failure>> = storeGateway.observeAvailability()

    override fun observePurchaseUpdates(): Flow<Answer<Unit, Failure>> = storeGateway.observePurchaseUpdates()

    override fun observeBillingIssues(): Flow<Answer<BillingIssue, Failure>> =
        billingIssueLocalDataSource.observeIssues()

    override suspend fun getPremiumOffers(): Answer<List<PremiumOffer>, Failure> = storeGateway.queryOffers()

    override suspend fun purchasePremium(
        productId: ProductId,
    ): Answer<Unit, Failure> = storeGateway.launchPurchase(productId)

    override suspend fun getPurchases(): Answer<List<StorePurchase>, Failure> = storeGateway.queryPurchases()
        .onCoSuccess { purchases -> reportIssues(purchases) }

    override suspend fun acknowledgePurchase(
        token: PurchaseToken,
    ): Answer<Unit, Failure> = storeGateway.acknowledgePurchase(token)
        .onCoFailure { failure -> billingIssueLocalDataSource.reportIssue(BillingIssue.AcknowledgeFailed(failure)) }

    override suspend fun saveEntitlement(
        status: PremiumEntitlement.Status,
        token: PurchaseToken?,
        purchasedAtMillis: Long?,
    ): Answer<Unit, Failure> = entitlementLocalDataSource.saveEntitlement(
        PremiumEntitlement(
            status = status,
            token = token,
            updatedAtMillis = clock.now().toEpochMilliseconds(),
            purchasedAtMillis = purchasedAtMillis,
        ),
    )

    override fun observePurchaseInProgress(): Flow<Answer<Boolean, Failure>> =
        purchaseProgressLocalDataSource.observePurchaseInProgress()

    override suspend fun startPurchase(): Answer<Unit, Failure> = purchaseProgressLocalDataSource.startPurchase()

    override suspend fun finishPurchase(): Answer<Unit, Failure> = purchaseProgressLocalDataSource.finishPurchase()

    private suspend fun reportIssues(
        purchases: List<StorePurchase>,
    ) {
        purchases.mapNotNull { purchase -> toIssue(purchase) }
            .forEach { issue -> billingIssueLocalDataSource.reportIssue(issue) }
    }

    private fun toIssue(
        purchase: StorePurchase,
    ): BillingIssue? = when (purchase) {
        is StorePurchase.Verified -> null
        is StorePurchase.Rejected -> BillingIssue.PurchaseRejected(purchase.productId)
        is StorePurchase.NotJudged -> BillingIssue.PurchaseNotJudged(purchase.productId, purchase.reason)
    }
}
