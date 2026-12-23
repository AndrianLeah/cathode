package io.github.andrianleah.cathode.core.navigation

import org.junit.Test
import kotlin.test.assertEquals

class SearchKeyTest {
    @Test
    fun `a press waits for the page that listens, and is taken once`() {
        val key = SearchKey()
        assertEquals(false, key.take())

        key.press()
        key.press()
        assertEquals(true, key.pressed.value)
        assertEquals(listOf(true, false), List(2) { key.take() })
        assertEquals(false, key.pressed.value)
    }
}
