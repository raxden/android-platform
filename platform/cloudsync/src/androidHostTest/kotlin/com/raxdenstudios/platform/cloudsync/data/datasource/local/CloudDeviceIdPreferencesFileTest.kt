package com.raxdenstudios.platform.cloudsync.data.datasource.local

import android.content.Context
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.cloudsync.CloudSyncConfig
import com.raxdenstudios.platform.cloudsync.di.modules.CloudSyncDataDIModule
import com.raxdenstudios.platform.cloudsync.document.CloudDeviceId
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
 * Users already have `shared_prefs/cloud_save_device.xml` with the string `device_id`, written with plain
 * `SharedPreferences`. The data source comes from [CloudSyncDataDIModule], as in the app. The name and the keys
 * are written here as literals on purpose, so a change of a name, a key or a type fails.
 */
@RunWith(RobolectricTestRunner::class)
internal class CloudDeviceIdPreferencesFileTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val sharedPreferences = context.getSharedPreferences("cloud_save_device", Context.MODE_PRIVATE)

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
    private val dataSource by lazy { koinApplication.koin.get<CloudDeviceIdLocalDataSource>() }

    @After
    fun tearDown() {
        koinApplication.close()
    }

    @Test
    fun `Given a file with the device id When it is read Then it is returned`() = runTest {
        assertTrue(sharedPreferences.edit().putString("device_id", "stored-id").commit())

        assertEquals(Answer.Success(CloudDeviceId("stored-id")), dataSource.getDeviceId())
    }

    @Test
    fun `Given no file When the id is read Then a new one is stored under the same key and type`() = runTest {
        val result = dataSource.getDeviceId()

        val id = (result as Answer.Success).value.value
        assertEquals(id, java.util.UUID.fromString(id).toString())
        assertEquals(mapOf("device_id" to id), sharedPreferences.all)
    }
}
