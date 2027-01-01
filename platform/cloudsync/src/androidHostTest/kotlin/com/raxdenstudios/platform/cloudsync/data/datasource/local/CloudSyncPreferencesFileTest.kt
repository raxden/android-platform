package com.raxdenstudios.platform.cloudsync.data.datasource.local

import android.content.Context
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.cloudsync.CloudSyncConfig
import com.raxdenstudios.platform.cloudsync.di.modules.CloudSyncDataDIModule
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.testutil.CloudSyncFixtures
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Users already have `shared_prefs/cloud_save.xml` with `owner_uid`, `version`, `last_synced_at` and `dirty`, written
 * with plain `SharedPreferences`. The data source comes from [CloudSyncDataDIModule], as in the app. The name and the
 * keys are written here as literals on purpose, so a change of a name, a key or a type fails.
 */
@RunWith(RobolectricTestRunner::class)
internal class CloudSyncPreferencesFileTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val sharedPreferences = context.getSharedPreferences("cloud_save", Context.MODE_PRIVATE)

    private val koinApplication = koinApplication {
        androidContext(context)
        modules(
            module {
                single<DispatcherProvider> { TestDispatcherProvider() }
            },
            CloudSyncDataDIModule(CloudSyncConfig("https://api.example.com/", isAccountAvailable = false)).get(),
        )
    }

    // Created on first use: the data source may read the file when it is built.
    private val dataSource by lazy { koinApplication.koin.get<CloudSyncLocalDataSource>() }

    @After
    fun tearDown() {
        koinApplication.close()
    }

    @Test
    fun `Given a file with every key When the record is read Then it is loaded`() = runTest {
        assertTrue(
            sharedPreferences.edit()
                .putString("owner_uid", "uid-1")
                .putLong("version", 42L)
                .putLong("last_synced_at", 1_000L)
                .putBoolean("dirty", true)
                .commit(),
        )

        assertEquals(Answer.Success(CloudSyncFixtures.record.copy(isDirty = true)), dataSource.getRecord())
    }

    @Test
    fun `Given a record is saved When the file is read Then it has the same keys and types`() = runTest {
        dataSource.update { CloudSyncFixtures.record }

        assertEquals(
            mapOf("owner_uid" to "uid-1", "version" to 42L, "last_synced_at" to 1_000L, "dirty" to false),
            sharedPreferences.all,
        )
    }

    @Test
    fun `Given a stored record When its nullable fields are cleared Then their keys are removed`() = runTest {
        dataSource.update { CloudSyncFixtures.record }

        dataSource.update { CloudSyncRecord(isDirty = true) }

        assertEquals(mapOf("dirty" to true), sharedPreferences.all)
    }

    @Test
    fun `Given no file When the record is read Then it is the empty record`() = runTest {
        assertEquals(Answer.Success(CloudSyncRecord.empty), dataSource.getRecord())
    }
}
