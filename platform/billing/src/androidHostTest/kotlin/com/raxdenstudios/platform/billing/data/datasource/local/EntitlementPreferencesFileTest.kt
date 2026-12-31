package com.raxdenstudios.platform.billing.data.datasource.local

import android.content.Context
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.billing.BillingConfig
import com.raxdenstudios.platform.billing.di.modules.BillingDataDIModule
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.testing.premium
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The users of the apps already have `shared_prefs/premium_entitlement.xml`. The data source comes from the DI module,
 * as in the app, and the name, keys, types and states are literals on purpose, so any change of them fails here.
 */
@RunWith(RobolectricTestRunner::class)
internal class EntitlementPreferencesFileTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val sharedPreferences = context.getSharedPreferences("premium_entitlement", Context.MODE_PRIVATE)
    private val koinApplication = koinApplication {
        androidContext(context)
        modules(
            module { single<DispatcherProvider> { TestDispatcherProvider() } },
            BillingDataDIModule(BillingConfig(productIds = setOf(premium), licenseKey = "")).get(),
        )
    }

    // Created on first use: it reads the file when it is built.
    private val dataSource by lazy { koinApplication.koin.get<EntitlementLocalDataSource>() }

    private val owned = PremiumEntitlement(
        status = PremiumEntitlement.Status.Owned,
        token = PurchaseToken("purchase-token"),
        updatedAtMillis = 42L,
        purchasedAtMillis = 21L,
    )

    @After
    fun tearDown() {
        koinApplication.close()
    }

    @Test
    fun `Given the file of SquareBits When read Then Premium is owned with its time of purchase`() = runTest {
        sharedPreferences.edit()
            .putString("state", "Owned")
            .putString("token", "purchase-token")
            .putLong("updated_at", 42L)
            .putLong("purchased_at", 21L)
            .commit()

        assertThat(dataSource.getEntitlement()).isEqualTo(Answer.Success(owned))
    }

    @Test
    fun `Given the file of RadioSquare without purchased_at When read Then the time of purchase is unknown`() =
        runTest {
            sharedPreferences.edit()
                .putString("state", "Owned")
                .putString("token", "purchase-token")
                .putLong("updated_at", 42L)
                .commit()

            assertThat(dataSource.getEntitlement()).isEqualTo(Answer.Success(owned.copy(purchasedAtMillis = null)))
        }

    @Test
    fun `Given a pending purchase in the file When read Then it is pending`() = runTest {
        sharedPreferences.edit().putString("state", "Pending").putLong("updated_at", 42L).commit()

        assertThat(dataSource.getEntitlement())
            .isEqualTo(Answer.Success(PremiumEntitlement(PremiumEntitlement.Status.Pending, null, 42L)))
    }

    @Test
    fun `Given a state of a later version in the file When read Then Premium is not owned`() = runTest {
        sharedPreferences.edit().putString("state", "Other").putString("token", "purchase-token").commit()

        assertThat(dataSource.getEntitlement()).isEqualTo(Answer.Success(PremiumEntitlement.default))
    }

    @Test
    fun `Given Premium is saved When the file is read by the old code Then it has the same keys and types`() = runTest {
        dataSource.saveEntitlement(owned)

        assertThat(sharedPreferences.all).containsExactly(
            "state",
            "Owned",
            "token",
            "purchase-token",
            "updated_at",
            42L,
            "purchased_at",
            21L,
        )
    }

    @Test
    fun `Given Premium is lost When it is saved Then the token is removed and the time is 0`() = runTest {
        dataSource.saveEntitlement(owned)

        dataSource.saveEntitlement(PremiumEntitlement(PremiumEntitlement.Status.NotOwned, null, updatedAtMillis = 50L))

        assertThat(sharedPreferences.all)
            .containsExactly("state", "NotOwned", "updated_at", 50L, "purchased_at", 0L)
    }
}
