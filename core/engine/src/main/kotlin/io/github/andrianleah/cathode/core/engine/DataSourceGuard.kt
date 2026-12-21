package io.github.andrianleah.cathode.core.engine

import android.content.Context
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData

/**
 * Keeps the player's data source off Cronet, which Cathode does not ship. SmartTube's ErrorFixerController rotates the
 * data source on playback errors (Cronet, Default, OkHttp) and may pick Cronet; opened without Cronet in the APK, the
 * player would crash on `NoClassDefFoundError`. So the source is rewritten before every open and restart, to Default:
 * what upstream's own build without Cronet starts on, and the one choice that keeps the rotation going through both
 * sources Cathode ships (to OkHttp, Cronet would turn back into OkHttp, and Default would never be tried). The Shield
 * starts on OkHttp anyway (`Utils.getFasterDataSource`).
 */
object DataSourceGuard {
    fun safe(source: Int): Int =
        if (source == PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET) {
            PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT
        } else {
            source
        }

    fun enforce(context: Context) {
        val tweaks = PlayerTweaksData.instance(context)
        val current = tweaks.playerDataSource
        val safe = safe(current)
        if (safe != current) tweaks.playerDataSource = safe
    }

    /** For the smoke run only: stores a source without the guard, to check that the guard catches it. */
    fun storeRaw(context: Context, source: Int) {
        PlayerTweaksData.instance(context).playerDataSource = source
    }
}
