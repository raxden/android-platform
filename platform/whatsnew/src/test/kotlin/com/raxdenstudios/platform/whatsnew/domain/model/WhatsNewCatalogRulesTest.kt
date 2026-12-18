package com.raxdenstudios.platform.whatsnew.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

internal class WhatsNewCatalogRulesTest {

    private val catalog = catalogOf(release("1.14.0", 1), release("1.16.0", 1), release("1.18.0", 1))

    @Test
    fun `Given a release in range When newestInRange Then returns it`() {
        val result = WhatsNewCatalogRules.newestInRange(catalog, v("1.15.0"), v("1.16.1"))

        assertEquals("1.16.0", result?.version)
    }

    @Test
    fun `Given last seen is the release version When newestInRange Then returns null`() {
        val result = WhatsNewCatalogRules.newestInRange(catalog, v("1.16.0"), v("1.16.1"))

        assertNull(result)
    }

    @Test
    fun `Given several releases in range When newestInRange Then returns only the newest`() {
        val result = WhatsNewCatalogRules.newestInRange(catalog, v("1.13.0"), v("1.17.0"))

        assertEquals("1.16.0", result?.version)
    }

    @Test
    fun `Given a fresh last seen ZERO When newestInRange Then returns the release equal to installed`() {
        val result = WhatsNewCatalogRules.newestInRange(catalog, AppVersion.ZERO, v("1.16.0"))

        assertEquals("1.16.0", result?.version)
    }

    @Test
    fun `Given catalog order is shuffled When newestInRange Then still returns the newest`() {
        val shuffled = catalogOf(release("1.16.0", 1), release("1.14.0", 1))

        val result = WhatsNewCatalogRules.newestInRange(shuffled, AppVersion.ZERO, v("1.17.0"))

        assertEquals("1.16.0", result?.version)
    }

    @Test
    fun `Given a valid catalog When validate Then does not throw`() {
        WhatsNewCatalogRules.validate(catalogOf(release("1.16.0", 1), release("1.17.0", 4)))
    }

    @Test
    fun `Given a version with two numbers When validate Then throws naming the version`() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            WhatsNewCatalogRules.validate(catalogOf(release("1.16", 1)))
        }

        assertTrue(error.message.orEmpty().contains("1.16"))
    }

    @Test
    fun `Given a version with a suffix When validate Then throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            WhatsNewCatalogRules.validate(catalogOf(release("1.16.0-beta", 1)))
        }
    }

    @Test
    fun `Given a release without items When validate Then throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            WhatsNewCatalogRules.validate(catalogOf(release("1.16.0", 0)))
        }
    }

    @Test
    fun `Given a release with five items When validate Then throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            WhatsNewCatalogRules.validate(catalogOf(release("1.16.0", 5)))
        }
    }

    @Test
    fun `Given two releases with the same version When validate Then throws naming the duplicate version`() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            WhatsNewCatalogRules.validate(catalogOf(release("1.15.0", 1), release("1.16.0", 1), release("1.16.0", 2)))
        }

        assertTrue(error.message.orEmpty().contains("1.16.0"))
    }

    private fun v(
        value: String,
    ): AppVersion = requireNotNull(AppVersion.parse(value))

    private fun release(
        version: String,
        itemCount: Int,
    ) = WhatsNewRelease(
        version = version,
        items = List(itemCount) { WhatsNewItem(icon = 0, title = 0, body = 0) },
    )

    private fun catalogOf(
        vararg releases: WhatsNewRelease,
    ) = object : WhatsNewCatalog {
        override val releases: List<WhatsNewRelease> = releases.toList()
    }
}
