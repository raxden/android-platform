package com.raxdenstudios.platform.engagement.di.module

import com.raxdenstudios.platform.engagement.domain.EngagementPolicyProvider
import com.raxdenstudios.platform.engagement.domain.model.EngagementPolicy
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.time.Duration.Companion.days

internal class EngagementDIModuleTest {

    private var koin: Koin? = null

    @After
    fun tearDown() {
        koin?.close()
    }

    @Test
    fun `Given only the engagement module When resolving the provider Then it answers the default policy`() = runTest {
        val koin = startKoin()

        val policy = koin.get<EngagementPolicyProvider>().policy()

        assertEquals(EngagementPolicy(), policy)
    }

    @Test
    fun `Given an app bound policy When resolving the provider Then it answers the app policy`() = runTest {
        val appPolicy = EngagementPolicy(minInstallAge = 1.days)
        val koin = startKoin(module { factory { appPolicy } })

        val policy = koin.get<EngagementPolicyProvider>().policy()

        assertEquals(appPolicy, policy)
    }

    @Test
    fun `Given an app bound provider When resolving the provider Then the app provider wins`() = runTest {
        val appProvider = EngagementPolicyProvider { EngagementPolicy(minInstallAge = 2.days) }
        val koin = startKoin(
            module { factory { EngagementPolicy(minInstallAge = 1.days) } },
            module { factory<EngagementPolicyProvider> { appProvider } },
        )

        val resolved = koin.get<EngagementPolicyProvider>()

        assertSame(appProvider, resolved)
        assertEquals(EngagementPolicy(minInstallAge = 2.days), resolved.policy())
    }

    private fun startKoin(
        vararg appModules: Module,
    ): Koin = koinApplication {
        modules(EngagementDIModule().get(), *appModules)
    }.koin.also { koin = it }
}
