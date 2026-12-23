package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.listener.PlayerEventListener
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class HeldEndTest {
    /** What the engine hears, in turn. */
    private val heard = mutableListOf<String>()
    private val engine = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(PlayerEventListener::class.java)) { _, method, _ ->
        heard += method.name
        if (method.returnType == Boolean::class.javaPrimitiveType) false else null
    } as PlayerEventListener

    private var ended = true
    private val end = HeldEnd(engine) { ended }

    @Test
    fun `an end that nobody holds goes through at once, as all else does`() {
        end.onPlay()
        end.onPlayEnd()

        assertEquals(listOf("onPlay", "onPlayEnd"), heard)
    }

    @Test
    fun `a held one waits, and goes through once when it is let go`() {
        end.held = true
        end.onPlayEnd()
        end.onPause()
        assertEquals(listOf("onPause"), heard)

        end.held = false
        end.held = true
        end.held = false

        assertEquals(listOf("onPause", "onPlayEnd"), heard)
    }

    @Test
    fun `let go before the end, nothing was waiting`() {
        end.held = true
        end.held = false
        assertEquals(emptyList(), heard)
    }

    @Test
    fun `after a seek back the video goes on, and its next end counts`() {
        end.held = true
        end.onPlayEnd()
        ended = false
        end.held = false
        assertEquals(emptyList(), heard)

        ended = true
        end.held = true
        end.held = false
        assertEquals(emptyList(), heard)
        end.onPlayEnd()
        assertEquals(listOf("onPlayEnd"), heard)
    }

    @Test
    fun `the end of a video that is no longer there is forgotten, even while the player is still in it`() {
        end.held = true
        end.onPlayEnd()

        end.forget()
        end.held = false

        assertEquals(emptyList(), heard)
    }
}
