package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class ConnectionTest {
    private val online = MutableStateFlow(true)
    private val connection = object : Connection {
        override val online = this@ConnectionTest.online
    }
    private var gone = 0

    @Test
    fun `it is not back if it was there all along`() = runBlocking {
        assertEquals(false, connection.cameBack { gone++ })
        assertEquals(0, gone)
    }

    @Test
    fun `it is back once it returns, and says at once that it had gone`() = runBlocking {
        online.value = false
        val back = async(Dispatchers.Unconfined) { connection.cameBack { gone++ } }
        assertEquals(1, gone)
        assertEquals(false, back.isCompleted)

        online.value = true
        assertEquals(true, back.await())
        assertEquals(1, gone)
    }
}
