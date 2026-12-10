package com.raxdenstudios.platform.games.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.domain.model.GamesSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * The Play Games session of this process, kept in memory: Play Games signs the player in again on every launch, so it
 * is never persisted. Starts as [GamesSession.Unknown].
 */
internal interface GamesSessionLocalDataSource {

    /** Emits the current session at once and again after every change. */
    fun observeSession(): Flow<Answer<GamesSession, Failure>>

    /** The session stored last; [GamesSession.Unknown] until the first update. */
    suspend fun getSession(): Answer<GamesSession, Failure>

    /** Replaces the stored session, which every observer then receives. */
    suspend fun updateSession(
        session: GamesSession,
    ): Answer<Unit, Failure>
}

internal class GamesSessionLocalDataSourceImpl : GamesSessionLocalDataSource {

    private val store = MutableStateFlow<GamesSession>(GamesSession.Unknown)

    override fun observeSession(): Flow<Answer<GamesSession, Failure>> =
        store.map { session -> Answer.Success(session) }

    override suspend fun getSession(): Answer<GamesSession, Failure> = Answer.Success(store.value)

    override suspend fun updateSession(
        session: GamesSession,
    ): Answer<Unit, Failure> {
        store.value = session
        return Answer.Success(Unit)
    }
}
