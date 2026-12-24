package io.github.andrianleah.cathode.core.update

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

sealed interface Download {
    data class Progress(val bytes: Long) : Download
    data class Done(val file: File) : Download
    data object Failed : Download
}

interface ReleaseDownloader {
    /** Blocks whoever collects it: collect it away from the main thread. */
    fun download(release: Release): Flow<Download>

    /** Deletes what an earlier run left. */
    fun clean()
}

private const val BUFFER = 64 * 1024
private const val STEP = 256 * 1024L

/**
 * Downloads a release's APK into [dir], a folder of the app's cache that is this class's alone, and says how far it is
 * every 256 KB. It is [Download.Done] only when the whole file came and its SHA-256 is the release's; anything else,
 * a full disk included, deletes what was written.
 */
class ApkDownloader(private val http: Http, private val dir: File) : ReleaseDownloader {
    override fun download(release: Release): Flow<Download> = flow {
        dir.mkdirs()
        val file = File(dir, "cathode-${release.version}.apk")
        var whole = false
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var bytes = 0L
            http.get(release.url, emptyMap()).use { reply ->
                if (reply.code != 200) throw IOException("the download answered ${reply.code}")
                file.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER)
                    var nextSaid = STEP
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = reply.body.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        bytes += read
                        if (bytes >= nextSaid) {
                            emit(Download.Progress(bytes))
                            nextSaid = bytes + STEP
                        }
                    }
                }
            }
            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            whole = bytes == release.size && release.sha256?.equals(sha256, ignoreCase = true) != false
            emit(if (whole) Download.Done(file) else Download.Failed)
        } catch (e: CancellationException) {
            whole = false
            throw e
        } catch (e: IOException) {
            emit(Download.Failed)
        } finally {
            if (!whole) file.delete()
        }
    }

    override fun clean() {
        dir.listFiles()?.forEach { it.delete() }
    }
}
