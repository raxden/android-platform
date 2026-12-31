package com.raxdenstudios.platform.billing.data.datasource.remote

import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken

/** Builds the Play Billing client and the parameters of each of its calls for the Premium products. */
internal interface BillingParamsFactory {

    /**
     * The client of the process: pending purchases enabled for one-time products and automatic service reconnection
     * (Play Billing Library 8 or later), with [listener] receiving every purchase update.
     */
    fun createBillingClient(
        context: Context,
        listener: PurchasesUpdatedListener,
    ): BillingClient

    /** The details of every Premium product of the app, in one query. */
    fun createProductsQuery(): QueryProductDetailsParams

    /** The one-time (`INAPP`) purchases of the Play account. */
    fun createPurchasesQuery(): QueryPurchasesParams

    fun createAcknowledgeParams(
        token: PurchaseToken,
    ): AcknowledgePurchaseParams

    /** The purchase flow of [productDetails], with its default one-time offer when Play returns one. */
    fun createFlowParams(
        productDetails: ProductDetails,
    ): BillingFlowParams
}

internal class BillingParamsFactoryImpl(
    private val productIds: Set<ProductId>,
) : BillingParamsFactory {

    override fun createBillingClient(
        context: Context,
        listener: PurchasesUpdatedListener,
    ): BillingClient = BillingClient.newBuilder(context)
        .setListener(listener)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    override fun createProductsQuery(): QueryProductDetailsParams = QueryProductDetailsParams.newBuilder()
        .setProductList(productIds.map(::toInAppProduct))
        .build()

    override fun createPurchasesQuery(): QueryPurchasesParams = QueryPurchasesParams.newBuilder()
        .setProductType(ProductType.INAPP)
        .build()

    override fun createAcknowledgeParams(
        token: PurchaseToken,
    ): AcknowledgePurchaseParams = AcknowledgePurchaseParams.newBuilder()
        .setPurchaseToken(token.value)
        .build()

    override fun createFlowParams(
        productDetails: ProductDetails,
    ): BillingFlowParams {
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)
        productDetails.oneTimePurchaseOfferDetails?.offerToken?.let { token -> productParams.setOfferToken(token) }
        return BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams.build()))
            .build()
    }

    private fun toInAppProduct(
        productId: ProductId,
    ): QueryProductDetailsParams.Product = QueryProductDetailsParams.Product.newBuilder()
        .setProductId(productId.value)
        .setProductType(ProductType.INAPP)
        .build()
}
