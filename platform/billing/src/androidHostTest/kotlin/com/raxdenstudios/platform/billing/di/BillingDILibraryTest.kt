package com.raxdenstudios.platform.billing.di

import android.content.Context
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.preferences.KeyValueStore
import com.raxdenstudios.platform.billing.BillingConfig
import com.raxdenstudios.platform.billing.activity.BillingActivityBinder
import com.raxdenstudios.platform.billing.activity.BillingActivityProvider
import com.raxdenstudios.platform.billing.data.datasource.remote.PlayStoreGateway
import com.raxdenstudios.platform.billing.domain.GetPremiumLastSyncUseCase
import com.raxdenstudios.platform.billing.domain.GetPremiumOffersUseCase
import com.raxdenstudios.platform.billing.domain.ObserveBillingIssuesUseCase
import com.raxdenstudios.platform.billing.domain.ObserveIsPremiumUseCase
import com.raxdenstudios.platform.billing.domain.ObservePremiumOwnershipUseCase
import com.raxdenstudios.platform.billing.domain.ObservePremiumPurchaseInProgressUseCase
import com.raxdenstudios.platform.billing.domain.ObservePremiumUseCase
import com.raxdenstudios.platform.billing.domain.ObservePurchaseUpdatesUseCase
import com.raxdenstudios.platform.billing.domain.PurchasePremiumUseCase
import com.raxdenstudios.platform.billing.domain.RestorePurchasesUseCase
import com.raxdenstudios.platform.billing.domain.SyncPurchasesUseCase
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.billing.redeem.RedeemCodeIntentFactory
import com.raxdenstudios.platform.billing.store.PremiumStoreGateway
import com.raxdenstudios.platform.billing.store.playStoreQualifier
import com.raxdenstudios.platform.billing.testing.FakePremiumStoreGateway
import com.raxdenstudios.platform.billing.testing.paid
import com.raxdenstudios.platform.billing.testing.premium
import com.raxdenstudios.platform.core.di.CoreDILibrary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.time.Clock

@RunWith(RobolectricTestRunner::class)
internal class BillingDILibraryTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val library = BillingDILibrary(BillingConfig(productIds = setOf(premium), licenseKey = ""))
    private val koinApplications = mutableListOf<KoinApplication>()

    private fun koin(
        vararg appModules: Module,
    ): Koin = koinApplication {
        androidContext(context)
        modules((CoreDILibrary().getModules() + library.getModules()).map { it.get() } + appModules)
    }.also { application -> koinApplications += application }.koin

    @After
    fun tearDown() {
        koinApplications.forEach { application -> application.close() }
    }

    @Test
    fun `Given the library When its public types are resolved Then all of them are bound`() {
        val koin = koin()

        listOf(
            koin.get<SyncPurchasesUseCase>(),
            koin.get<PurchasePremiumUseCase>(),
            koin.get<RestorePurchasesUseCase>(),
            koin.get<ObservePremiumUseCase>(),
            koin.get<ObserveIsPremiumUseCase>(),
            koin.get<ObservePremiumOwnershipUseCase>(),
            koin.get<ObservePremiumPurchaseInProgressUseCase>(),
            koin.get<ObservePurchaseUpdatesUseCase>(),
            koin.get<ObserveBillingIssuesUseCase>(),
            koin.get<GetPremiumOffersUseCase>(),
            koin.get<GetPremiumLastSyncUseCase>(),
            koin.get<RedeemCodeIntentFactory>(),
        ).forEach { definition -> assertThat(definition).isNotNull() }
        assertThat(koin.get<BillingActivityBinder>()).isSameInstanceAs(koin.get<BillingActivityProvider>())
    }

    @Test
    fun `Given the library When a type that is not its own is asked for Then there is none`() {
        val koin = koin()

        assertThat(koin.getOrNull<KeyValueStore>()).isNull()
        assertThat(koin.getOrNull<Clock>()).isNull()
        assertThat(koin.getOrNull<BillingConfig>()).isNull()
    }

    @Test
    fun `Given the library When the store is resolved Then it is one Google Play gateway`() {
        val koin = koin()

        assertThat(koin.get<PremiumStoreGateway>()).isInstanceOf(PlayStoreGateway::class.java)
        assertThat(koin.get<PremiumStoreGateway>()).isSameInstanceAs(koin.get<PremiumStoreGateway>(playStoreQualifier))
    }

    @Test
    fun `Given an app with its own store When it syncs Then that store answers and Google Play is still there`() =
        runTest {
            val store = FakePremiumStoreGateway().apply { lists(paid()) }
            val koin = koin(module { single<PremiumStoreGateway> { store } })

            assertThat(koin.get<SyncPurchasesUseCase>()(SyncPurchasesUseCase.Params))
                .isEqualTo(Answer.Success(PremiumState.Owned))
            assertThat(koin.get<ObserveIsPremiumUseCase>()(ObserveIsPremiumUseCase.Params).first())
                .isEqualTo(Answer.Success(true))
            assertThat(koin.get<PremiumStoreGateway>(playStoreQualifier)).isInstanceOf(PlayStoreGateway::class.java)
        }
}
