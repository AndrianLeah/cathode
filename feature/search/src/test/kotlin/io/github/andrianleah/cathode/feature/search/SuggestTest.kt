package io.github.andrianleah.cathode.feature.search

import org.junit.Test
import kotlin.test.assertEquals

class SuggestTest {
    private val past = listOf("cabin by hand", "rain on a window", "Cable car", "cabbage", "northern lights live", "sourdough")

    private fun past(text: String) = Suggestion(text, past = true)
    private fun new(text: String) = Suggestion(text, past = false)

    @Test
    fun `with nothing typed, the last four past searches`() {
        val last = past.take(4).map(::past)
        assertEquals(last, suggest("", past, service = emptyList()))
        assertEquals(last, suggest("  ", past, service = listOf("of older words")))
        assertEquals(emptyList(), suggest("", past = emptyList(), service = emptyList()))
    }

    @Test
    fun `two past ones at most that begin with the words, then the service's, four in all`() {
        assertEquals(
            listOf(past("cabin by hand"), past("Cable car"), new("cabin in the snow"), new("cabinet")),
            suggest("CAb", past, listOf("cabin in the snow", "cabinet", "cabrio")),
        )
    }

    @Test
    fun `none is there twice, whatever its capitals`() {
        assertEquals(
            listOf(past("Cable car"), new("cable"), new("cable tv")),
            suggest("cabl", past, listOf("cable CAR", "cable", "Cable", "cable tv")),
        )
    }

    @Test
    fun `a space typed first counts for nothing, one typed last does`() {
        assertEquals(listOf(past("rain on a window")), suggest(" rain ", past, emptyList()))
        assertEquals(emptyList(), suggest("cab ", past, emptyList()))
    }

    @Test
    fun `the service may suggest what begins otherwise`() {
        assertEquals(listOf(new("sourdough bread")), suggest("suor", past, listOf("sourdough bread")))
    }
}
