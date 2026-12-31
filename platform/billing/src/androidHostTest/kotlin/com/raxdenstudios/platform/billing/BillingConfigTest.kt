package com.raxdenstudios.platform.billing

import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.billing.testing.premium
import org.junit.Assert.assertThrows
import org.junit.Test

internal class BillingConfigTest {

    @Test
    fun `Given no products When created Then it fails`() {
        assertThrows(IllegalArgumentException::class.java) {
            BillingConfig(productIds = emptySet(), licenseKey = "key")
        }
    }

    @Test
    fun `Given a blank product When created Then it fails`() {
        assertThrows(IllegalArgumentException::class.java) {
            BillingConfig(productIds = setOf(premium, ProductId(" ")), licenseKey = "key")
        }
    }

    @Test
    fun `Given a blank licence key When created Then it is accepted and unverified purchases are not allowed`() {
        val config = BillingConfig(productIds = setOf(premium), licenseKey = "")

        assertThat(config.allowUnverifiedPurchases).isFalse()
    }

    @Test
    fun `Given the set of products changes later When read Then the config is the same`() {
        val productIds = mutableSetOf(premium)
        val config = BillingConfig(productIds = productIds, licenseKey = "key")

        productIds.clear()

        assertThat(config.productIds).containsExactly(premium)
    }
}
