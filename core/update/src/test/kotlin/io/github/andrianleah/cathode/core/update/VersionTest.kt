package io.github.andrianleah.cathode.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    /** The same three as build-logic's `CathodeReleaseTest`: an APK's version code and [Version.code] must agree. */
    @Test
    fun theCodeIsTheOneTheApkHas() {
        assertEquals(100, Version.parse("0.1.0")!!.code)
        assertEquals(10000, Version.parse("1.0.0")!!.code)
        assertEquals(10234, Version.parse("1.2.34")!!.code)
    }

    @Test
    fun versionsCompare() {
        assertEquals(11002, Version.parse("1.10.2")!!.code)
        assertTrue(Version.parse("v0.4.0")!! > Version.parse("v0.3.12")!!)
        assertEquals("0.4.0", Version.parse("v0.4.0").toString())
    }

    @Test
    fun peopleReadNoLastZero() {
        assertEquals("1.0", Version.parse("1.0.0")!!.shown)
        assertEquals("1.1", Version.parse("1.1.0")!!.shown)
        assertEquals("1.0.1", Version.parse("1.0.1")!!.shown)
    }

    /** Only plain vX.Y.Z tags are versions; anything else is never offered, and a build named so is offered nothing. */
    @Test
    fun oddTagsAreNotVersions() {
        val tooHigh = listOf("v0.100.0", "0.0.100", "999999.0.0", "99999999999.0.0")
        for (text in listOf("v0.4", "v0.4.0-rc1", "0.1.0-dev", "latest", "") + tooHigh) {
            assertNull(Version.parse(text), text)
        }
    }

    private fun assertNull(actual: Version?, text: String) = assertNull("'$text' is no version", actual)
}
