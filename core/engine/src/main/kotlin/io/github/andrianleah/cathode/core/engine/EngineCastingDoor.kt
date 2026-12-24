package io.github.andrianleah.cathode.core.engine

import android.app.Application
import android.os.PowerManager
import com.liskovsoft.mediaserviceinterfaces.RemoteControlService
import com.liskovsoft.mediaserviceinterfaces.data.Command
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.RemoteController
import com.liskovsoft.smartyoutubetv2.common.prefs.RemoteControlData
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.reactivex.Observable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.rx2.awaitFirst
import kotlinx.coroutines.rx2.awaitFirstOrNull

/**
 * SmartTube's RemoteController, which listens while its "device link" is on, and does by itself all that a phone asks for.
 * Its commands come from a [PhoneLine]. It keeps the service that it has them from in a private field: hence the
 * reflection, and EngineCastingDoorTest, which fails when an engine of another version keeps it elsewhere.
 */
internal class EngineCastingDoor(
    private val app: Application,
    private val wake: () -> Unit = app::wakeTv,
    line: (() -> Observable<Command>)? = null,
) : CastingDoor {
    private val line by lazy { line ?: PhoneLine()::commands }
    private val data by lazy { RemoteControlData.instance(app) }
    private val service get() = YouTubeServiceManager.instance().remoteControlService

    private val _connections = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val connections: Flow<Unit> = _connections.asSharedFlow()

    override suspend fun code(): String? = service.pairingCodeObserve.awaitFirst()

    override fun listen(on: Boolean) {
        if (on) prepare()
        if (data.isDeviceLinkEnabled != on) data.enableDeviceLink(on)
    }

    override suspend fun forget() {
        service.resetDataObserve().awaitFirstOrNull()
        data.isConnectedBefore = false
    }

    /** Makes the engine's player, if nothing has played yet: the controller comes with it, and waits before it listens. */
    private fun prepare() {
        val controller = EnginePlayback.presenter(app).getController(RemoteController::class.java)
        val from = SERVICE.get(controller) as RemoteControlService
        if (from !is Heard) SERVICE.set(controller, Heard(from))
    }

    private inner class Heard(service: RemoteControlService) : RemoteControlService by service {
        override fun getCommandObserve(): Observable<Command> = line()
            .doOnNext(::before)
            .doAfterNext { EnginePlayback.gate.onCommandDone() }
            // The controller also stops when it fails on a command, and would not begin again: told of a change, it looks
            // whether it is to listen.
            .doOnDispose { Utils.post(data::onDataChange) }
    }

    private fun before(command: Command) {
        val gate = EnginePlayback.gate
        // The engine still has the screen of a player that was left, and would ask Play of that one. While one is closing
        // it must have it: it writes down the place in the video only when the screen has gone.
        if (!gate.hasVideo && !EnginePlayback.hasScreen) EnginePlayback.presenter(app).setView(null)
        if (command.type in SHOWING || command.type in MOVING && gate.hasVideo) wake()
        gate.onCommand()
        if (command.type == Command.TYPE_CONNECTED) _connections.tryEmit(Unit)
    }

    private companion object {
        /** What a phone says to have a video on the TV, and to go on to another one. */
        val SHOWING = setOf(Command.TYPE_OPEN_VIDEO, Command.TYPE_PLAY)
        val MOVING = setOf(Command.TYPE_NEXT, Command.TYPE_PREVIOUS)

        val SERVICE = RemoteController::class.java.getDeclaredField("mRemoteControlService").apply { isAccessible = true }
    }
}

/**
 * Ends the TV's screen saver: on Android 11, a player that is opened under it stays there, and does not even begin.
 * Android 15 and 16 pass over this, and end it by themselves.
 */
@Suppress("DEPRECATION") // What came in its place needs an activity that is already in front.
internal fun Application.wakeTv() = getSystemService(PowerManager::class.java)
    .newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "cathode:cast")
    .acquire(WAKE_MS)

private const val WAKE_MS = 1_000L
