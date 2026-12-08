package com.raxdenstudios.platform.games.data.provider

import android.content.Context
import android.content.res.Resources
import com.raxdenstudios.platform.games.domain.model.GamesAchievementKey
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

internal class GamesAchievementIdProviderImplTest {

    private val solved10 = GamesAchievementKey("solved_10")
    private val streak7 = GamesAchievementKey("streak_7")

    private val resources: Resources = mockk {
        every { getString(any()) } answers { "id-${firstArg<Int>()}" }
    }
    private val appContext: Context = mockk {
        every { resources } returns this@GamesAchievementIdProviderImplTest.resources
    }
    private val context: Context = mockk {
        every { applicationContext } returns appContext
    }

    private val provider = GamesAchievementIdProviderImpl(
        context = context,
        achievements = mapOf(solved10 to 11, streak7 to 22),
    )

    @Test
    fun `Given an achievement map When the ids are read Then each key resolves its string resource`() {
        assertEquals(
            mapOf(solved10 to "id-11", streak7 to "id-22"),
            provider.getAchievementIds(),
        )
    }

    @Test
    fun `Given a key with no achievement When mapped Then null is returned`() {
        assertNull(provider.getAchievementIds()[GamesAchievementKey("unknown_trophy")])
    }

    @Test
    fun `Given no achievements When the ids are read Then the result is empty`() {
        val empty = GamesAchievementIdProviderImpl(context = context, achievements = emptyMap())

        assertEquals(emptyMap<GamesAchievementKey, String>(), empty.getAchievementIds())
    }
}
