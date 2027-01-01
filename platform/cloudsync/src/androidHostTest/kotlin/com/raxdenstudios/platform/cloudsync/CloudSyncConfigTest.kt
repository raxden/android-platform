package com.raxdenstudios.platform.cloudsync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import kotlin.time.Clock

internal class CloudSyncConfigTest {

    @Test
    fun `Given a base url that ends in a slash When the config is created Then it is kept`() {
        val config = CloudSyncConfig(baseUrl = "https://api.example.com/", isAccountAvailable = true)

        assertEquals("https://api.example.com/", config.baseUrl)
        assertEquals(Clock.System, config.clock)
    }

    @Test
    fun `Given a base url that is blank or does not end in a slash When the config is created Then it throws`() {
        listOf("", " ", "https://api.example.com").forEach { baseUrl ->
            assertThrows(baseUrl, IllegalArgumentException::class.java) {
                CloudSyncConfig(baseUrl = baseUrl, isAccountAvailable = true)
            }
        }
    }
}
