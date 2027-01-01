package com.raxdenstudios.platform.cloudsync.di

import android.content.Context
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.cloudsync.CloudSyncConfig
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudDeviceIdLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSaveBackupLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSyncLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.executor.CloudSyncWorkExecutor
import com.raxdenstudios.platform.cloudsync.di.modules.CloudSyncDataDIModule
import com.raxdenstudios.platform.cloudsync.testutil.CloudSyncFixtures
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/**
 * Every name the library leaves on the device. Installed apps already have them, so none may ever change: a new name
 * makes each user a new one. They are literals here on purpose; never replace them with the constants of the library.
 */
@RunWith(RobolectricTestRunner::class)
internal class CloudSyncStoredNamesTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    private val koinApplication = koinApplication {
        androidContext(context)
        modules(
            module {
                single<DispatcherProvider> { TestDispatcherProvider() }
            },
            CloudSyncDataDIModule(CloudSyncConfig("https://api.example.com/", isAccountAvailable = false)).get(),
        )
    }
    private val koin = koinApplication.koin

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
    }

    @After
    fun tearDown() {
        koinApplication.close()
    }

    @Test
    fun `Given a record and a device id When they are stored Then only the two known files and their keys exist`() =
        runTest {
            koin.get<CloudSyncLocalDataSource>().update { CloudSyncFixtures.record }
            koin.get<CloudDeviceIdLocalDataSource>().getDeviceId()

            assertEquals(
                setOf("owner_uid", "version", "last_synced_at", "dirty"),
                context.getSharedPreferences("cloud_save", Context.MODE_PRIVATE).all.keys,
            )
            assertEquals(
                setOf("device_id"),
                context.getSharedPreferences("cloud_save_device", Context.MODE_PRIVATE).all.keys,
            )
        }

    @Test
    fun `Given two backups When they are written Then they are the two known files of filesDir`() = runTest {
        val dataSource = koin.get<CloudSaveBackupLocalDataSource>()

        dataSource.write(byteArrayOf(1))
        dataSource.write(byteArrayOf(2))

        assertArrayEquals(byteArrayOf(2), File(context.filesDir, "cloud_save_backup.json.gz").readBytes())
        assertArrayEquals(byteArrayOf(1), File(context.filesDir, "cloud_save_backup.1.json.gz").readBytes())
    }

    @Test
    fun `Given an upload When it is scheduled Then it is the known unique work`() = runTest {
        koin.get<CloudSyncWorkExecutor>().scheduleUpload()

        val works = WorkManager.getInstance(context).getWorkInfosForUniqueWork("cloud_save_upload").get()

        assertEquals(listOf(WorkInfo.State.ENQUEUED), works.map { work -> work.state })
    }
}
