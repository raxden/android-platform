package com.raxdenstudios.platform.consent.data.datasource.local

import android.content.SharedPreferences
import androidx.core.content.edit
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.commons.preferences.ext.getJson
import com.raxdenstudios.commons.preferences.ext.putJson
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.serialization.json.Json

/** The last policy received from Remote Config, so the app start never waits for the network. */
internal interface ConsentPolicyLocalDataSource {

    /**
     * The policy of this process: the one saved when it was first read, or the default one when there is none. It
     * never changes while the process lives, not even after [save].
     */
    suspend fun get(): Answer<ConsentPolicy, Failure>

    /** Keeps [policy] for the next process. */
    suspend fun save(
        policy: ConsentPolicy,
    ): Answer<Unit, Failure>
}

/** Single instance: the policy is loaded once per process. */
internal class ConsentPolicyLocalDataSourceImpl(
    private val sharedPreferences: SharedPreferences,
) : ConsentPolicyLocalDataSource {

    // The defaults are written too: changing one later must not change the meaning of a saved policy.
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val policy: ConsentPolicy = sharedPreferences.getJson(POLICY_KEY, json) ?: ConsentPolicy()

    override suspend fun get(): Answer<ConsentPolicy, Failure> = Answer.Success(policy)

    override suspend fun save(
        policy: ConsentPolicy,
    ): Answer<Unit, Failure> = coRunCatching {
        sharedPreferences.edit { putJson(POLICY_KEY, policy, json) }
    }.thenFailure { error -> error.toUnknownError("Error saving the consent policy") }

    private companion object {
        const val POLICY_KEY = "consent_policy"
    }
}
