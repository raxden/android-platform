package com.raxdenstudios.platform.games.data.datasource.local

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.games.domain.model.GamesPlayer
import com.raxdenstudios.platform.games.domain.model.GamesSession
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class GamesSessionLocalDataSourceImplTest {

    private lateinit var dataSource: GamesSessionLocalDataSourceImpl

    @Before
    fun setUp() {
        dataSource = GamesSessionLocalDataSourceImpl()
    }

    @Test
    fun `Given a new data source When the session is read Then it is Unknown`() = runTest {
        assertEquals(Answer.Success(GamesSession.Unknown), dataSource.getSession())
    }

    @Test
    fun `Given a session When it is updated Then it is read back`() = runTest {
        val session = GamesSession.SignedIn(GamesPlayer.mock)

        assertEquals(Answer.Success(Unit), dataSource.updateSession(session))

        assertEquals(Answer.Success(session), dataSource.getSession())
    }

    @Test
    fun `Given an observer When the session changes Then the current and every new session are emitted`() = runTest {
        dataSource.observeSession().test {
            assertEquals(Answer.Success(GamesSession.Unknown), awaitItem())

            dataSource.updateSession(GamesSession.SignedOut)

            assertEquals(Answer.Success(GamesSession.SignedOut), awaitItem())
        }
    }
}
