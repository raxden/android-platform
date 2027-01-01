package com.raxdenstudios.platform.cloudsync.data.datasource.local

/** Gzip, which each platform does with its own API. */
internal interface CloudSaveCompressor {

    fun compress(
        bytes: ByteArray,
    ): ByteArray

    /** Throws when [bytes] are not gzip. */
    fun decompress(
        bytes: ByteArray,
    ): ByteArray
}
