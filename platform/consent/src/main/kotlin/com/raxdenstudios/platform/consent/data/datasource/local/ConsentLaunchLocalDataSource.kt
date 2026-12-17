package com.raxdenstudios.platform.consent.data.datasource.local

import android.content.SharedPreferences
import androidx.core.content.edit
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure

/** Counts the launches of the app: the processes in which the user opened an activity. */
internal interface ConsentLaunchLocalDataSource {

    /** Number of the launch this process is, or would be if the user opens the app: 1 is the first. */
    suspend fun getNumber(): Answer<Int, Failure>

    /** Counts this process as a launch. Only the first call has an effect; [getNumber] does not change. */
    suspend fun register(): Answer<Unit, Failure>
}

/** Single instance: the number is loaded once, so it is the same during the whole process. */
internal class ConsentLaunchLocalDataSourceImpl(
    private val sharedPreferences: SharedPreferences,
) : ConsentLaunchLocalDataSource {

    private val number: Int by lazy { sharedPreferences.getInt(LAUNCH_COUNT_KEY, 0) + 1 }

    override suspend fun getNumber(): Answer<Int, Failure> = coRunCatching {
        number
    }.thenFailure { error -> error.toUnknownError("Error reading the launch number") }

    override suspend fun register(): Answer<Unit, Failure> = coRunCatching {
        sharedPreferences.edit { putInt(LAUNCH_COUNT_KEY, number) }
    }.thenFailure { error -> error.toUnknownError("Error saving the launch number") }

    private companion object {
        const val LAUNCH_COUNT_KEY = "consent_launch_count"
    }
}
