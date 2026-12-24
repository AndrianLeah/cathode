import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class CathodeReleaseTest {
    /** The same three as `core:update`'s `VersionTest`: the two formulas must agree. */
    @Test
    fun theCodeIsTheOneTheUpdaterCompares() {
        assertEquals(100, versionCodeOf("0.1.0"))
        assertEquals(10000, versionCodeOf("1.0.0"))
        assertEquals(10234, versionCodeOf("1.2.34"))
    }

    @Test
    fun onlyPlainVersionsBuild() {
        for (name in listOf("0.4", "0.4.0-rc1", "0.100.0", "0.0.100", "latest", "v0.4.0", "200000.0.0", "99999999999.0.0")) {
            assertThrows(name, IllegalArgumentException::class.java) { versionCodeOf(name) }
        }
    }

    private fun key(environment: Map<String, String>, properties: String?) = releaseKeyOf(environment::get, properties)

    private val set = mapOf("CATHODE_KEYSTORE" to "/keys/ci.p12", "CATHODE_STORE_PASSWORD" to "from-ci")
    private val written = "CATHODE_KEYSTORE=C:/keys/own.p12\nCATHODE_STORE_PASSWORD=from-file"

    @Test
    fun theKeyIsTheEnvironmentsElseTheFiles() {
        val fromEnvironment = key(set, written)!!
        assertEquals(File("/keys/ci.p12"), fromEnvironment.store)
        assertEquals("from-ci", fromEnvironment.password)
        assertEquals("cathode", fromEnvironment.alias)
        assertEquals(File("C:/keys/own.p12"), key(emptyMap(), written)!!.store)
    }

    @Test
    fun halfAKeyIsNone() {
        assertNull(key(emptyMap(), null))
        assertNull(key(set - "CATHODE_STORE_PASSWORD", null))
        assertNull(key(emptyMap(), "CATHODE_KEYSTORE=C:/keys/own.p12"))
        assertNull(key(set.mapValues { "" }, "CATHODE_STORE_PASSWORD=from-file"))
    }
}
