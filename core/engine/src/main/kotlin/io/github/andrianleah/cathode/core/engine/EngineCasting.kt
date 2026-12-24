package io.github.andrianleah.cathode.core.engine

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import io.github.andrianleah.cathode.core.model.Casting
import io.github.andrianleah.cathode.core.model.Linking
import io.github.andrianleah.cathode.core.model.WakePermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

/** What casting needs of the engine, which does all that a phone asks for by itself. */
internal interface CastingDoor {
    /** Once for each phone that connects. */
    val connections: Flow<Unit>

    /** A new code from the service, as it writes it. */
    suspend fun code(): String?

    fun listen(on: Boolean)

    /** From now on this TV is another one to every phone. */
    suspend fun forget()
}

/** Android's permission to come to the front from behind. */
internal interface OverlayDoor {
    /** Something may have changed it. */
    val changes: Flow<Unit>
    fun now(): WakePermission
    fun openSettings()
}

/**
 * Casting over SmartTube's RemoteController. This says when it listens: while Cathode is in front, with a phone linked or
 * a code that shows; and always when a cast may also open Cathode.
 */
class EngineCasting internal constructor(
    private val kept: SharedPreferences,
    private val door: CastingDoor,
    private val overlay: OverlayDoor,
    inFront: Flow<Boolean>,
    scope: CoroutineScope,
) : Casting {
    /** Call after [EngineSetup.install], before any activity shows. */
    constructor(app: Application, scope: CoroutineScope) : this(
        app.getSharedPreferences("casting", Context.MODE_PRIVATE), EngineCastingDoor(app), AndroidOverlay(app), InFront(app).now, scope,
    )

    private val _linked = MutableStateFlow(kept.getBoolean(LINKED, false))
    override val linked: StateFlow<Boolean> = _linked.asStateFlow()
    private val _wakes = MutableStateFlow(kept.getBoolean(WAKES, false))
    override val wakes: StateFlow<Boolean> = _wakes.asStateFlow()

    private val permitted = MutableStateFlow(overlay.now())

    /** How many codes show. */
    private val codes = MutableStateFlow(0)

    /** Whether a cast opens Cathode while the TV shows something else: a phone is linked, you want it, and Android lets it. */
    val waking: StateFlow<Boolean> = combine(_linked, _wakes, permitted, ::wakesNow)
        .stateIn(scope, SharingStarted.Eagerly, wakesNow(_linked.value, _wakes.value, permitted.value))

    init {
        scope.launch { overlay.changes.collect { permission() } }
        scope.launch { inFront.collect { if (it) permission() } }
        scope.launch {
            delay(START)
            combine(codes, _linked, inFront, waking) { codes, linked, inFront, waking -> waking || inFront && (linked || codes > 0) }
                .distinctUntilChanged()
                .collect(door::listen)
        }
    }

    // The code first, then listening: both would otherwise make this TV known to the service, each as another one.
    override fun link(): Flow<Linking> = flow {
        val code = codeNow()
        codes.update { it + 1 }
        try {
            coroutineScope {
                val phone = async(start = CoroutineStart.UNDISPATCHED) { door.connections.first() }
                emit(Linking.Code(code))
                phone.await()
            }
            setLinked()
            emit(Linking.Linked)
        } finally {
            codes.update { it - 1 }
        }
    }

    private suspend fun codeNow(): String {
        val written = try {
            door.code()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null // What the engine says of it may have the code in it.
        }
        val digits = written.orEmpty().filter(Char::isDigit)
        check(digits.isNotEmpty()) { "no code came" }
        return digits.chunked(3).joinToString(" ")
    }

    override fun setLinked() = keep(LINKED, _linked, true)

    override suspend fun unlink() {
        keep(LINKED, _linked, false)
        keep(WAKES, _wakes, false)
        if (codes.value == 0) door.listen(false)
        withContext(NonCancellable) { door.forget() }
    }

    override fun setWakes(on: Boolean) = keep(WAKES, _wakes, on)

    override fun permission(): WakePermission = overlay.now().also { permitted.value = it }

    override fun openSettings() = overlay.openSettings()

    private fun keep(name: String, state: MutableStateFlow<Boolean>, on: Boolean) {
        kept.edit { putBoolean(name, on) }
        state.value = on
    }

    private companion object {
        const val LINKED = "linked"
        const val WAKES = "wakes"

        /** Home comes first: listening makes all of the engine's player. */
        val START = 3.seconds

        fun wakesNow(linked: Boolean, wakes: Boolean, permission: WakePermission) = linked && wakes && permission == WakePermission.Granted
    }
}
