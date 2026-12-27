package io.github.andrianleah.cathode

import dagger.Lazy
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import javax.inject.Inject
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    /**
     * Whatever is made as the app starts can be what crashed: made before the report shows, no report ever would. What is
     * set is made all the same: the report is in Cathode's language.
     */
    @Test
    fun `nothing is made before the report of a crash but the reports and what is set`() {
        val given = MainActivity::class.java.declaredFields.filter { it.isAnnotationPresent(Inject::class.java) }
        assertEquals(setOf("reports", "language", "settings"), given.filter { it.type != Lazy::class.java }.map { it.name }.toSet())
    }
}
