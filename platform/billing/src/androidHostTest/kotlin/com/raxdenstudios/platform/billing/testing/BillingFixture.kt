package com.raxdenstudios.platform.billing.testing

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.commons.preferences.InMemoryKeyValueStore
import com.raxdenstudios.platform.billing.data.datasource.local.BillingIssueLocalDataSourceImpl
import com.raxdenstudios.platform.billing.data.datasource.local.EntitlementLocalDataSourceImpl
import com.raxdenstudios.platform.billing.data.datasource.local.PurchaseProgressLocalDataSourceImpl
import com.raxdenstudios.platform.billing.data.repository.PremiumRepositoryImpl
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PremiumPurchase
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.billing.domain.model.PurchaseNotJudgedReason
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.store.StorePurchase
import kotlin.time.Clock
import kotlin.time.Instant

internal val premium = ProductId("premium")
internal val premiumEarly = ProductId("premium_early")

/** The time of [BillingFixture.repository], so a stored entitlement can be compared. */
internal const val NOW_MILLIS = 5_000L

/** An entitlement stored before the test acts, with a time that no save of the test repeats. */
internal val ownedBefore = PremiumEntitlement(
    status = PremiumEntitlement.Status.Owned,
    token = PurchaseToken("before"),
    updatedAtMillis = 1_000L,
    purchasedAtMillis = 900L,
)

/** Everything of the library but the store and the file, which are in memory. */
internal class BillingFixture {

    val store = FakePremiumStoreGateway()
    val keyValueStore = InMemoryKeyValueStore()
    private val entitlementLocalDataSource = EntitlementLocalDataSourceImpl(keyValueStore, TestDispatcherProvider())

    val repository = PremiumRepositoryImpl(
        entitlementLocalDataSource = entitlementLocalDataSource,
        purchaseProgressLocalDataSource = PurchaseProgressLocalDataSourceImpl(),
        billingIssueLocalDataSource = BillingIssueLocalDataSourceImpl(),
        storeGateway = store,
        clock = object : Clock {
            override fun now(): Instant = Instant.fromEpochMilliseconds(NOW_MILLIS)
        },
    )

    suspend fun givenStored(
        entitlement: PremiumEntitlement,
    ) {
        check(entitlementLocalDataSource.saveEntitlement(entitlement) is Answer.Success)
    }

    suspend fun stored(): PremiumEntitlement = (entitlementLocalDataSource.getEntitlement() as Answer.Success).value
}

internal fun paid(
    productId: ProductId = premium,
    token: String = "paid",
    isAcknowledged: Boolean = true,
): StorePurchase = verified(productId, token, PremiumPurchase.State.Purchased, isAcknowledged)

internal fun pending(
    productId: ProductId = premium,
    token: String = "pending",
): StorePurchase = verified(productId, token, PremiumPurchase.State.Pending, isAcknowledged = false)

internal fun rejected(
    productId: ProductId = premium,
    token: String = "rejected",
): StorePurchase = StorePurchase.Rejected(productId, PurchaseToken(token))

internal fun notJudged(
    reason: PurchaseNotJudgedReason,
    productId: ProductId = premium,
): StorePurchase = StorePurchase.NotJudged(productId, reason)

private fun verified(
    productId: ProductId,
    token: String,
    state: PremiumPurchase.State,
    isAcknowledged: Boolean,
): StorePurchase = StorePurchase.Verified(
    PremiumPurchase(
        productId = productId,
        token = PurchaseToken(token),
        state = state,
        isAcknowledged = isAcknowledged,
        purchasedAtMillis = 700L,
    ),
)
