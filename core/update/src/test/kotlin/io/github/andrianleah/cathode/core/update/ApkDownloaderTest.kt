package io.github.andrianleah.cathode.core.update

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApkDownloaderTest {
    @get:Rule val folder = TemporaryFolder()

    private val bytes = ByteArray(600_000) { it.toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private val http = FakeHttp(body = { bytes.inputStream() })
    private val dir by lazy { File(folder.root, "update") }
    private val downloader by lazy { ApkDownloader(http, dir) }

    private fun release(size: Long = bytes.size.toLong(), sha256: String? = sha) =
        Release(Version(1, 2, 0), emptyList(), "https://example.test/cathode-arm64-v8a.apk", size, sha256)

    private suspend fun download(release: Release = release()) = downloader.download(release).toList()

    private fun left() = dir.list().orEmpty().toList()

    @Test
    fun progressEvery256KilobytesThenTheWholeFile() = runTest {
        val steps = download()
        val progress = steps.filterIsInstance<Download.Progress>().map { it.bytes }
        assertEquals(2, progress.size)
        assertTrue(progress.toString(), progress[0] >= 256 * 1024 && progress[1] - progress[0] >= 256 * 1024)
        assertArrayEquals(bytes, (steps.last() as Download.Done).file.readBytes())
    }

    @Test
    fun withNoDigestTheSizeIsEnough() = runTest {
        assertTrue(download(release(sha256 = null)).last() is Download.Done)
    }

    @Test
    fun aDigestInCapitalsIsTheSame() = runTest {
        assertTrue(download(release(sha256 = sha.uppercase())).last() is Download.Done)
    }

    @Test
    fun cutShortOrNotTheSameFileLeavesNothing() = runTest {
        assertEquals(Download.Failed, download(release(size = 700_000)).last())
        assertEquals(emptyList<String>(), left())
        assertEquals(Download.Failed, download(release(sha256 = "00")).last())
        assertEquals(emptyList<String>(), left())
        http.code = 500
        assertEquals(Download.Failed, download().last())
        assertEquals(emptyList<String>(), left())
    }

    /** A connection that drops and a full disk end alike, with an [IOException] half way. */
    @Test
    fun anErrorHalfWayLeavesNothing() = runTest {
        http.body = {
            object : InputStream() {
                private var given = 0
                override fun read(): Int = if (given++ < 300_000) 1 else throw IOException("No space left on device")
            }
        }
        assertEquals(Download.Failed, download().last())
        assertEquals(emptyList<String>(), left())
    }

    @Test
    fun cleaningTakesWhatAnEarlierRunLeft() {
        dir.mkdirs()
        File(dir, "cathode-0.9.0.apk").writeText("old")
        downloader.clean()
        assertEquals(emptyList<String>(), left())
    }
}
