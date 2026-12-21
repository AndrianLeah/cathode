package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData
import kotlin.test.Test
import kotlin.test.assertEquals

class DataSourceGuardTest {
    private val cronet = PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET
    private val default = PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT
    private val okHttp = PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP

    @Test
    fun `cronet becomes default`() {
        assertEquals(default, DataSourceGuard.safe(cronet))
    }

    @Test
    fun `other sources stay`() {
        assertEquals(default, DataSourceGuard.safe(default))
        assertEquals(okHttp, DataSourceGuard.safe(okHttp))
    }

    @Test
    fun `the error fixer's rotation reaches every source Cathode ships`() {
        // ErrorFixerController.getNextEngine's order when Cronet is not skipped.
        val rotation = arrayOf(cronet, default, okHttp)
        var source = okHttp
        val reached = (1..4).map {
            source = DataSourceGuard.safe(Helpers.getNextValue(rotation, source))
            source
        }.toSet()
        assertEquals(setOf(default, okHttp), reached)
    }
}
