package com.raxdenstudios.platform.cloudsync.data.datasource.local

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

internal class GzipCloudSaveCompressor : CloudSaveCompressor {

    override fun compress(
        bytes: ByteArray,
    ): ByteArray = ByteArrayOutputStream().use { output ->
        GZIPOutputStream(output).use { gzip -> gzip.write(bytes) }
        output.toByteArray()
    }

    override fun decompress(
        bytes: ByteArray,
    ): ByteArray = GZIPInputStream(ByteArrayInputStream(bytes)).use { gzip -> gzip.readBytes() }
}
