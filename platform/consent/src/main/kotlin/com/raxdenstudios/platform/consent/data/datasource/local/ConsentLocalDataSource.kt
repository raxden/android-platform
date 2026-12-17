package com.raxdenstudios.platform.consent.data.datasource.local

import android.content.SharedPreferences
import androidx.core.content.edit
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.commons.preferences.ext.getJson
import com.raxdenstudios.commons.preferences.ext.putJson
import com.raxdenstudios.platform.consent.domain.model.SavedConsent
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/** The answer of the user about data collection; null until they give one. */
internal interface ConsentLocalDataSource {

    /** Emits the saved answer now and on every change. One that cannot be read counts as no answer. */
    fun observe(): Flow<Answer<SavedConsent?, Failure>>

    suspend fun save(
        consent: SavedConsent,
    ): Answer<Unit, Failure>
}

/** Single instance: it keeps the answer in memory, so every observer sees each change. */
internal class ConsentLocalDataSourceImpl(
    private val sharedPreferences: SharedPreferences,
) : ConsentLocalDataSource {

    private val json = Json { ignoreUnknownKeys = true }
    private val consent = MutableStateFlow(load())

    override fun observe(): Flow<Answer<SavedConsent?, Failure>> = consent.map { value -> Answer.Success(value) }

    override suspend fun save(
        consent: SavedConsent,
    ): Answer<Unit, Failure> = coRunCatching {
        sharedPreferences.edit { putJson(CONSENT_KEY, consent, json) }
        this.consent.value = consent
    }.thenFailure { error -> error.toUnknownError("Error saving the data consent") }

    private fun load(): SavedConsent? = sharedPreferences.getJson(CONSENT_KEY, json)

    private companion object {
        // RadioSquare saved its answers with this key before the library existed: do not change it.
        const val CONSENT_KEY = "data_collection_consent"
    }
}
