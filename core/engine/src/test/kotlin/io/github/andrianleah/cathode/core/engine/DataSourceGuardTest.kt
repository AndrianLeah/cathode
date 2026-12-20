package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData
import kotlin.test.Test
import kotlin.test.assertEquals

class DataSourceGuardTest {
    @Test
    fun `cronet becomes okhttp`() {
        assertEquals(PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP, DataSourceGuard.safe(PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET))
    }

    @Test
    fun `other sources stay`() {
        assertEquals(PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT, DataSourceGuard.safe(PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT))
        assertEquals(PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP, DataSourceGuard.safe(PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP))
    }
}
