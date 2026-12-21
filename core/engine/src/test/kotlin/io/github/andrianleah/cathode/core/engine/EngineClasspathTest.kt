package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.googlecommon.common.helpers.ConnectionErrors
import java.net.SocketTimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals

/** Engine code that reaches classes Cathode's build might leave out. */
class EngineClasspathTest {
    @Test
    fun `the engine tells connection errors apart without Cronet's engine`() {
        // ConnectionErrors checks every error against Cronet's NetworkException first. The PoToken generators call it
        // when BotGuard fails to start: without Cronet's API classes that check throws NoClassDefFoundError there.
        assertEquals(ConnectionErrors.TIMED_OUT, ConnectionErrors.describe(SocketTimeoutException("read timed out")))
    }
}
