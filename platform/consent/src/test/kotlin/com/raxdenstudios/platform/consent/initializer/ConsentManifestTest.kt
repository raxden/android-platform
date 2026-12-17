package com.raxdenstudios.platform.consent.initializer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.NodeList
import java.io.File
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The merged manifest keeps Firebase Analytics and Crashlytics off, so nothing is collected before
 * `ConsentInitializer` allows it, and does not start that initializer by itself: it is opt-in.
 *
 * It reads the merged manifest of the variant under test: the Android Gradle plugin writes its path under
 * `android_merged_manifest` in `com/android/tools/test_config.properties`, which needs
 * `testOptions.unitTests.isIncludeAndroidResources = true`.
 */
internal class ConsentManifestTest {

    @Test
    fun `Given the merged manifest When reading the analytics switch Then collection is off`() {
        assertEquals("false", metaDataValue("firebase_analytics_collection_enabled"))
    }

    @Test
    fun `Given the merged manifest When reading the crashlytics switch Then collection is off`() {
        assertEquals("false", metaDataValue("firebase_crashlytics_collection_enabled"))
    }

    @Test
    fun `Given the merged manifest When reading the startup initializers Then ConsentInitializer is not declared`() {
        val names = mergedManifest().getElementsByTagName("meta-data").asElements()
            .map { element -> element.getAttributeNS(ANDROID_NS, "name") }

        assertFalse(names.toString(), ConsentInitializer::class.java.name in names)
    }

    private fun metaDataValue(
        name: String,
    ): String {
        val application = mergedManifest().getElementsByTagName("application").item(0) as Element
        return application.getElementsByTagName("meta-data").asElements()
            .first { element -> element.getAttributeNS(ANDROID_NS, "name") == name }
            .getAttributeNS(ANDROID_NS, "value")
    }

    private fun NodeList.asElements(): List<Element> = (0 until length).map { index -> item(index) as Element }

    private fun mergedManifest(): Document {
        val properties = Properties().apply {
            checkNotNull(ConsentManifestTest::class.java.classLoader.getResourceAsStream(TEST_CONFIG)) {
                "$TEST_CONFIG not found: is isIncludeAndroidResources enabled?"
            }.use(::load)
        }
        val path = checkNotNull(properties.getProperty(MERGED_MANIFEST_KEY)) {
            "$MERGED_MANIFEST_KEY missing from $TEST_CONFIG, available keys: ${properties.stringPropertyNames()}"
        }
        return DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(File(path))
    }

    private companion object {
        const val TEST_CONFIG = "com/android/tools/test_config.properties"
        const val MERGED_MANIFEST_KEY = "android_merged_manifest"
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    }
}
