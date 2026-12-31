package com.raxdenstudios.platform.billing.data.datasource.remote.mapper

import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import org.junit.Assert.assertEquals
import org.junit.Test

internal class BillingFailureMapperImplTest {

    private val mapper = BillingFailureMapperImpl()

    private fun map(
        code: Int,
    ): BillingFailure = mapper.toFailure(responseCode = code, debugMessage = "debug", operation = "Query")

    private fun message(
        code: Int,
    ) = "Query failed with code $code: debug"

    @Test
    fun `Given BILLING_UNAVAILABLE When mapped Then it is Unavailable`() {
        val code = BillingResponseCode.BILLING_UNAVAILABLE

        assertEquals(BillingFailure.Unavailable(message(code)), map(code))
    }

    @Test
    fun `Given FEATURE_NOT_SUPPORTED When mapped Then it is Unavailable`() {
        val code = BillingResponseCode.FEATURE_NOT_SUPPORTED

        assertEquals(BillingFailure.Unavailable(message(code)), map(code))
    }

    @Test
    fun `Given ITEM_UNAVAILABLE When mapped Then it is Unavailable`() {
        val code = BillingResponseCode.ITEM_UNAVAILABLE

        assertEquals(BillingFailure.Unavailable(message(code)), map(code))
    }

    @Test
    fun `Given USER_CANCELED When mapped Then it is UserCancelled`() {
        val code = BillingResponseCode.USER_CANCELED

        assertEquals(BillingFailure.UserCancelled(message(code)), map(code))
    }

    @Test
    fun `Given ITEM_ALREADY_OWNED When mapped Then it is AlreadyOwned`() {
        val code = BillingResponseCode.ITEM_ALREADY_OWNED

        assertEquals(BillingFailure.AlreadyOwned(message(code)), map(code))
    }

    @Test
    fun `Given NETWORK_ERROR When mapped Then it is Network`() {
        val code = BillingResponseCode.NETWORK_ERROR

        assertEquals(BillingFailure.Network(message(code)), map(code))
    }

    @Test
    fun `Given SERVICE_UNAVAILABLE When mapped Then it is ServiceUnavailable`() {
        val code = BillingResponseCode.SERVICE_UNAVAILABLE

        assertEquals(BillingFailure.ServiceUnavailable(message(code)), map(code))
    }

    @Test
    fun `Given SERVICE_DISCONNECTED When mapped Then it is ServiceUnavailable`() {
        val code = BillingResponseCode.SERVICE_DISCONNECTED

        assertEquals(BillingFailure.ServiceUnavailable(message(code)), map(code))
    }

    @Suppress("DEPRECATION")
    @Test
    fun `Given SERVICE_TIMEOUT When mapped Then it is ServiceUnavailable`() {
        val code = BillingResponseCode.SERVICE_TIMEOUT

        assertEquals(BillingFailure.ServiceUnavailable(message(code)), map(code))
    }

    @Test
    fun `Given DEVELOPER_ERROR When mapped Then it is Unknown with the code`() {
        val code = BillingResponseCode.DEVELOPER_ERROR

        assertEquals(BillingFailure.Unknown(code = code, message = message(code)), map(code))
    }

    @Test
    fun `Given ERROR When mapped Then it is Unknown with the code`() {
        val code = BillingResponseCode.ERROR

        assertEquals(BillingFailure.Unknown(code = code, message = message(code)), map(code))
    }

    @Test
    fun `Given an unmapped code When mapped Then it is Unknown with the code`() {
        assertEquals(BillingFailure.Unknown(code = 999, message = message(999)), map(999))
    }
}
