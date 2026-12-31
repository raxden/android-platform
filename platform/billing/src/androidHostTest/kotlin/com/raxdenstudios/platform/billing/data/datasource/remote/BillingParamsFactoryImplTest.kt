package com.raxdenstudios.platform.billing.data.datasource.remote

import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.testing.premium
import com.raxdenstudios.platform.billing.testing.premiumEarly
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Test

/** The builders of Play Billing give nothing back to read, so what the factory sets on them is verified. */
internal class BillingParamsFactoryImplTest {

    private val factory = BillingParamsFactoryImpl(productIds = setOf(premium, premiumEarly))

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `Given a listener When the client is created Then it has pending purchases and reconnects by itself`() {
        val context: Context = mockk()
        val listener: PurchasesUpdatedListener = mockk()
        val client: BillingClient = mockk()
        val builder: BillingClient.Builder = mockk()
        mockkStatic(BillingClient::class)
        every { BillingClient.newBuilder(context) } returns builder
        every { builder.setListener(any()) } returns builder
        every { builder.enablePendingPurchases(any()) } returns builder
        every { builder.enableAutoServiceReconnection() } returns builder
        every { builder.build() } returns client

        assertThat(factory.createBillingClient(context, listener)).isSameInstanceAs(client)

        verify { builder.setListener(listener) }
        verify { builder.enablePendingPurchases(any()) }
        verify { builder.enableAutoServiceReconnection() }
    }

    @Test
    fun `Given two products When the products query is created Then it asks for both as one-time products`() {
        val ids = mutableListOf<String>()
        val types = mutableListOf<String>()
        val productBuilder: QueryProductDetailsParams.Product.Builder = mockk()
        val queryBuilder: QueryProductDetailsParams.Builder = mockk()
        val query: QueryProductDetailsParams = mockk()
        mockkStatic(QueryProductDetailsParams::class, QueryProductDetailsParams.Product::class)
        every { QueryProductDetailsParams.Product.newBuilder() } returns productBuilder
        every { productBuilder.setProductId(capture(ids)) } returns productBuilder
        every { productBuilder.setProductType(capture(types)) } returns productBuilder
        every { productBuilder.build() } returns mockk()
        every { QueryProductDetailsParams.newBuilder() } returns queryBuilder
        every { queryBuilder.setProductList(any()) } returns queryBuilder
        every { queryBuilder.build() } returns query

        assertThat(factory.createProductsQuery()).isSameInstanceAs(query)

        assertThat(ids).containsExactly(premium.value, premiumEarly.value)
        assertThat(types).containsExactly(ProductType.INAPP, ProductType.INAPP)
        verify { queryBuilder.setProductList(match { products -> products.size == 2 }) }
    }

    @Test
    fun `When the purchases query is created Then it asks for one-time purchases`() {
        val builder: QueryPurchasesParams.Builder = mockk()
        val query: QueryPurchasesParams = mockk()
        mockkStatic(QueryPurchasesParams::class)
        every { QueryPurchasesParams.newBuilder() } returns builder
        every { builder.setProductType(any()) } returns builder
        every { builder.build() } returns query

        assertThat(factory.createPurchasesQuery()).isSameInstanceAs(query)

        verify { builder.setProductType(ProductType.INAPP) }
    }

    @Test
    fun `Given a token When the acknowledge params are created Then they carry it`() {
        val params = factory.createAcknowledgeParams(PurchaseToken("token"))

        assertThat(params.purchaseToken).isEqualTo("token")
    }

    @Test
    fun `Given a product with an offer token When the flow params are created Then the token is set`() {
        val productBuilder = givenFlowBuilders()

        factory.createFlowParams(productDetails(offerToken = "offer"))

        verify { productBuilder.setOfferToken("offer") }
    }

    @Test
    fun `Given a product with no offer token When the flow params are created Then none is set`() {
        val productBuilder = givenFlowBuilders()

        factory.createFlowParams(productDetails(offerToken = null))

        verify(exactly = 0) { productBuilder.setOfferToken(any()) }
    }

    private fun productDetails(
        offerToken: String?,
    ): ProductDetails {
        val offer: ProductDetails.OneTimePurchaseOfferDetails = mockk()
        every { offer.offerToken } returns offerToken
        return mockk { every { oneTimePurchaseOfferDetails } returns offer }
    }

    private fun givenFlowBuilders(): BillingFlowParams.ProductDetailsParams.Builder {
        val productBuilder: BillingFlowParams.ProductDetailsParams.Builder = mockk()
        val flowBuilder: BillingFlowParams.Builder = mockk()
        mockkStatic(BillingFlowParams::class, BillingFlowParams.ProductDetailsParams::class)
        every { BillingFlowParams.ProductDetailsParams.newBuilder() } returns productBuilder
        every { productBuilder.setProductDetails(any()) } returns productBuilder
        every { productBuilder.setOfferToken(any()) } returns productBuilder
        every { productBuilder.build() } returns mockk()
        every { BillingFlowParams.newBuilder() } returns flowBuilder
        every { flowBuilder.setProductDetailsParamsList(any()) } returns flowBuilder
        every { flowBuilder.build() } returns mockk()
        return productBuilder
    }
}
