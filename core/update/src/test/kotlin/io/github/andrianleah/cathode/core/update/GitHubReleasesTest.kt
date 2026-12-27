package io.github.andrianleah.cathode.core.update

import java.io.IOException
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GitHubReleasesTest {
    private val http = FakeHttp()
    private val releases = GitHubReleases(http, "1.0.0", listOf("arm64-v8a", "armeabi-v7a"))

    private fun asset(name: String, size: Long = 1_000, digest: String? = "sha256:ab12") = JSONObject()
        .put("name", name).put("size", size).put("browser_download_url", "https://example.test/$name")
        .put("digest", digest ?: JSONObject.NULL)

    private fun release(
        tag: String = "v1.2.0",
        body: Any = "- One\r\n- Two",
        assets: List<JSONObject> = listOf(
            asset("cathode-mapping.txt.gz"), asset("cathode-armeabi-v7a.apk", 900), asset("cathode-arm64-v8a.apk"),
        ),
        draft: Boolean = false,
        preRelease: Boolean = false,
    ): Release? {
        val json = JSONObject().put("tag_name", tag).put("body", body).put("draft", draft).put("prerelease", preRelease)
            .put("assets", JSONArray(assets))
        http.body = { json.toString().byteInputStream() }
        return releases.latest()
    }

    @Test
    fun theReleaseHasTheApkOfTheFirstAbiItHas() {
        assertEquals(
            Release(Version(1, 2, 0), listOf("One", "Two"), "https://example.test/cathode-arm64-v8a.apk", 1_000, "ab12"),
            release(),
        )
        val only32 = release(assets = listOf(asset("notes.txt"), asset("cathode-armeabi-v7a.apk", 900)))!!
        assertEquals("https://example.test/cathode-armeabi-v7a.apk", only32.url)
    }

    @Test
    fun itAsksTheLatestReleaseAsCathode() {
        release()
        val (url, headers) = http.asked.single()
        assertEquals("https://api.github.com/repos/AndrianLeah/cathode/releases/latest", url)
        assertEquals("Cathode/1.0.0", headers["User-Agent"])
        assertEquals("application/vnd.github+json", headers["Accept"])
        assertEquals(1, http.closed)
    }

    @Test
    fun aDigestMayBeAbsent() {
        assertNull(release(assets = listOf(asset("cathode-arm64-v8a.apk", digest = null)))!!.sha256)
        val bare = asset("cathode-arm64-v8a.apk").apply { remove("digest") }
        assertNull(release(assets = listOf(bare))!!.sha256)
    }

    @Test
    fun onlyLinesThatStartWithADashAreChangesAndSixAtMost() {
        val notes = "What is new\n\n# Title\n" + (1..40).joinToString("\n") { "- note $it" }
        assertEquals((1..6).map { "note $it" }, release(body = notes)!!.changes)
        assertEquals(emptyList<String>(), release(body = JSONObject.NULL)!!.changes)
    }

    @Test
    fun noReleaseNoApkADraftOrAnOddTagAreNoOffer() {
        assertNull(release(assets = listOf(asset("cathode-x86.apk"))))
        assertNull(release(assets = emptyList()))
        assertNull(release(tag = "nightly"))
        assertNull(release(tag = "v1.2.0-rc1"))
        assertNull(release(draft = true))
        assertNull(release(preRelease = true))
        http.code = 404
        assertNull(releases.latest())
    }

    @Test
    fun anotherCodeNoNetworkOrNoJsonAreNoAnswer() {
        http.code = 403
        assertThrows(IOException::class.java) { releases.latest() }
        http.code = 200
        http.body = { "<html>Sign in to the network</html>".byteInputStream() }
        assertThrows(IOException::class.java) { releases.latest() }
        http.body = { "{}".byteInputStream() }
        assertThrows(IOException::class.java) { releases.latest() }
        http.body = { throw IOException("offline") }
        assertThrows(IOException::class.java) { releases.latest() }
    }
}
