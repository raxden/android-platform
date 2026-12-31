package com.raxdenstudios.platform.billing.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.commons.preferences.KeyValueStore
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * The last [PremiumEntitlement] confirmed by the store, kept in its own file ([PREFERENCES_NAME]: `state`, `token`,
 * `updated_at`, `purchased_at`) and mirrored in memory, so Premium is known at once and offline. A missing or unknown
 * state reads as [PremiumEntitlement.default] (not owned), and a missing `purchased_at` (written by an app version
 * before it existed) as an unknown time of purchase. Bound as a single instance: it holds the mirror.
 *
 * Users already have this file. Its name, keys, types and state names never change.
 */
internal interface EntitlementLocalDataSource {

    /** Emits the stored entitlement at once and after every change; it never emits a [Failure]. */
    fun observeEntitlement(): Flow<Answer<PremiumEntitlement, Failure>>

    /** The current entitlement, read from the in-memory mirror; never a [Failure]. */
    suspend fun getEntitlement(): Answer<PremiumEntitlement, Failure>

    /** Writes [entitlement] to the file, then updates the mirror; a [Failure] leaves both unchanged. */
    suspend fun saveEntitlement(
        entitlement: PremiumEntitlement,
    ): Answer<Unit, Failure>

    companion object {

        /** On Android, `shared_prefs/premium_entitlement.xml` in the data directory of the app. */
        const val PREFERENCES_NAME = "premium_entitlement"
    }
}

internal class EntitlementLocalDataSourceImpl(
    private val keyValueStore: KeyValueStore,
    private val dispatcherProvider: DispatcherProvider,
) : EntitlementLocalDataSource {

    private val entitlement = MutableStateFlow(load())

    override fun observeEntitlement(): Flow<Answer<PremiumEntitlement, Failure>> =
        entitlement.map { value -> Answer.Success(value) }

    override suspend fun getEntitlement(): Answer<PremiumEntitlement, Failure> = Answer.Success(entitlement.value)

    override suspend fun saveEntitlement(
        entitlement: PremiumEntitlement,
    ): Answer<Unit, Failure> = withContext(dispatcherProvider.io) {
        coRunCatching {
            val isWritten = keyValueStore.edit {
                putString(STATE_KEY, entitlement.status.name)
                putString(TOKEN_KEY, entitlement.token?.value)
                putLong(UPDATED_AT_KEY, entitlement.updatedAtMillis)
                putLong(PURCHASED_AT_KEY, entitlement.purchasedAtMillis ?: UNKNOWN_TIME)
            }
            check(isWritten) { "The Premium entitlement ${entitlement.status} could not be written" }
            this@EntitlementLocalDataSourceImpl.entitlement.value = entitlement
        }.thenFailure { error -> error.toUnknownError("Error saving the Premium entitlement") }
    }

    private fun load(): PremiumEntitlement {
        val status = PremiumEntitlement.Status.entries
            .firstOrNull { status -> status.name == keyValueStore.getString(STATE_KEY) }
            ?: return PremiumEntitlement.default
        return PremiumEntitlement(
            status = status,
            token = keyValueStore.getString(TOKEN_KEY)?.let(::PurchaseToken),
            updatedAtMillis = keyValueStore.getLong(UPDATED_AT_KEY, 0L),
            purchasedAtMillis = keyValueStore.getLong(PURCHASED_AT_KEY, UNKNOWN_TIME)
                .takeIf { millis -> millis != UNKNOWN_TIME },
        )
    }

    private companion object {
        const val STATE_KEY = "state"
        const val TOKEN_KEY = "token"
        const val UPDATED_AT_KEY = "updated_at"
        const val PURCHASED_AT_KEY = "purchased_at"
        const val UNKNOWN_TIME = 0L
    }
}
