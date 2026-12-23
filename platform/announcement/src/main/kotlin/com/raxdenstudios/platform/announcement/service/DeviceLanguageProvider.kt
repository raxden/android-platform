package com.raxdenstudios.platform.announcement.service

import android.content.Context
import androidx.core.os.ConfigurationCompat

/**
 * The languages the app's text is resolved in, preferred first, as BCP 47 tags (`es-ES`, `pt-BR`): those of the
 * application resources, so an announcement comes in the same language as the rest of the app (the per-app language
 * on Android 13+, the device languages otherwise). Read at the moment it is asked for.
 */
internal interface DeviceLanguageProvider {

    fun languageTags(): List<String>
}

internal class DeviceLanguageProviderImpl(
    private val context: Context,
) : DeviceLanguageProvider {

    override fun languageTags(): List<String> = ConfigurationCompat.getLocales(context.resources.configuration)
        .toLanguageTags()
        .split(TAG_SEPARATOR)
        .filter(String::isNotBlank)

    private companion object {
        const val TAG_SEPARATOR = ","
    }
}
