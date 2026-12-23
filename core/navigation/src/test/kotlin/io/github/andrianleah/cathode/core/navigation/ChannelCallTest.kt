package io.github.andrianleah.cathode.core.navigation

import io.github.andrianleah.cathode.core.model.Channel
import org.junit.Test
import kotlin.test.assertEquals

class ChannelCallTest {
    private val one = Channel("one", "One", "", null)
    private val two = Channel("two", "Two", "", null)

    @Test
    fun `the last channel asked for waits for the shell, and is taken once`() {
        val call = ChannelCall()
        assertEquals(null, call.take())

        call.call(one)
        call.call(two)
        assertEquals(two, call.waiting.value)
        assertEquals(listOf(two, null), List(2) { call.take() })
        assertEquals(null, call.waiting.value)
    }
}
