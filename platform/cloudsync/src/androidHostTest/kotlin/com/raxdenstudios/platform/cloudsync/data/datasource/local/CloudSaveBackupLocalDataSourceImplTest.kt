package com.raxdenstudios.platform.cloudsync.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
internal class CloudSaveBackupLocalDataSourceImplTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcherProvider = TestDispatcherProvider(UnconfinedTestDispatcher())

    @Test
    fun `Given a payload When it is written Then cloud_save_backup json gz holds it`() = runTest {
        val payload = byteArrayOf(1, 2, 3)

        val result = CloudSaveBackupLocalDataSourceImpl(folder.root, dispatcherProvider).write(payload)

        assertEquals(Answer.Success(Unit), result)
        assertEquals("cloud_save_backup.json.gz", CloudSaveBackupLocalDataSource.FILE_NAME)
        assertArrayEquals(payload, File(folder.root, "cloud_save_backup.json.gz").readBytes())
    }

    @Test
    fun `Given a previous backup When a new payload is written Then the previous one moves to the second slot`() =
        runTest {
            val dataSource = CloudSaveBackupLocalDataSourceImpl(folder.root, dispatcherProvider)
            dataSource.write(byteArrayOf(1, 2, 3, 4, 5))

            dataSource.write(byteArrayOf(9))

            assertArrayEquals(byteArrayOf(9), File(folder.root, "cloud_save_backup.json.gz").readBytes())
            assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5), File(folder.root, "cloud_save_backup.1.json.gz").readBytes())
        }

    @Test
    fun `Given two previous backups When a third is written Then only the last two are kept`() = runTest {
        val dataSource = CloudSaveBackupLocalDataSourceImpl(folder.root, dispatcherProvider)
        dataSource.write(byteArrayOf(1))
        dataSource.write(byteArrayOf(2))

        dataSource.write(byteArrayOf(3))

        assertArrayEquals(byteArrayOf(3), File(folder.root, CloudSaveBackupLocalDataSource.FILE_NAME).readBytes())
        assertArrayEquals(
            byteArrayOf(2),
            File(folder.root, CloudSaveBackupLocalDataSource.PREVIOUS_FILE_NAME).readBytes(),
        )
        assertEquals(2, folder.root.list()?.size)
    }

    @Test
    fun `Given a payload When it is written Then no temporary file is left behind`() = runTest {
        CloudSaveBackupLocalDataSourceImpl(folder.root, dispatcherProvider).write(byteArrayOf(1))

        assertEquals(listOf("cloud_save_backup.json.gz"), folder.root.list()?.toList())
    }

    @Test
    fun `Given a directory that does not exist When a payload is written Then it fails`() = runTest {
        val missing = File(folder.root, "missing")

        val result = CloudSaveBackupLocalDataSourceImpl(missing, dispatcherProvider).write(byteArrayOf(1))

        assertTrue(result is Answer.Failure)
        assertFalse(missing.exists())
    }
}
