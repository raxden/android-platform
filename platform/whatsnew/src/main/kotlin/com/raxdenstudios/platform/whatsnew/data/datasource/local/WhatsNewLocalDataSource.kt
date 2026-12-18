package com.raxdenstudios.platform.whatsnew.data.datasource.local

import android.content.SharedPreferences
import androidx.core.content.edit
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion
import kotlinx.coroutines.withContext

/** The last app version whose news the user saw, kept in the `SharedPreferences` the app binds in Koin. */
internal interface WhatsNewLocalDataSource {

    /** The saved version; null when nothing is saved or the saved value cannot be read as `x.y.z`. */
    suspend fun getLastSeen(): Answer<AppVersion?, Failure>

    /** Saves [version] as seen, as an `x.y.z` string such as `"1.16.0"`. */
    suspend fun saveLastSeen(
        version: AppVersion,
    ): Answer<Unit, Failure>
}

internal class WhatsNewLocalDataSourceImpl(
    private val sharedPreferences: SharedPreferences,
    private val dispatcherProvider: DispatcherProvider,
) : WhatsNewLocalDataSource {

    override suspend fun getLastSeen(): Answer<AppVersion?, Failure> = withContext(dispatcherProvider.io) {
        coRunCatching {
            sharedPreferences.getString(LAST_SEEN_VERSION_KEY, null)?.let(AppVersion::parse)
        }.thenFailure { error -> error.toUnknownError("Error reading the last seen what's new version") }
    }

    override suspend fun saveLastSeen(
        version: AppVersion,
    ): Answer<Unit, Failure> = withContext(dispatcherProvider.io) {
        coRunCatching {
            sharedPreferences.edit { putString(LAST_SEEN_VERSION_KEY, version.toString()) }
        }.thenFailure { error -> error.toUnknownError("Error saving the last seen what's new version") }
    }

    private companion object {
        const val LAST_SEEN_VERSION_KEY = "whatsnew_last_seen_version"
    }
}
