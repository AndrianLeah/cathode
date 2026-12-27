package io.github.andrianleah.cathode.core.report

import android.content.Context
import android.os.Build
import android.os.Process
import io.github.andrianleah.cathode.core.model.Report
import io.github.andrianleah.cathode.core.model.Reports
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The TV, and its memory now. */
internal class Device(val tv: String, val android: String, val bits: Int, val freeMb: Int, val totalMb: Int)

/**
 * The report of the run [before] this one, if it crashed, and the last crash there was, each kept in [folder] as the link that
 * carries it. What takes time is done in the [background], from the start where the run ended on the screen or with an error,
 * else when Settings asks.
 */
class AndroidReports internal constructor(
    private val folder: File,
    private val before: LastRun?,
    private val version: String,
    private val device: () -> Device,
    private val endingOf: suspend (LastRun) -> Ending,
    private val links: () -> ReportLinks,
    private val clock: () -> Long,
    private val background: CoroutineScope,
) : Reports {
    /** The last crash, once it was shown or needn't be; and before that. */
    private val kept = File(folder, "last")
    private val toCome = File(folder, "new")

    /** There from when one is about to show until it has. */
    private val trying = File(folder, "trying")

    /** The kinds that were shown, a line for each. */
    private val seen = File(folder, "seen")

    private val crash = MutableStateFlow<Report?>(null)
    private var lastTime: String? = null

    override var waiting = before?.endedBadly == true || toCome.exists()
        private set

    private val looked = background.async(start = if (waiting) CoroutineStart.DEFAULT else CoroutineStart.LAZY) { look() }

    override val last: StateFlow<Report?>
        get() = crash.also { looked.start() }

    private suspend fun look() {
        if (trying.exists()) {
            // It was about to show and never did: whatever stopped it, this start isn't stopped too.
            toCome.takeIf(File::exists)?.let { seenNow(it) }
        }
        val run = before?.takeIf { it.endedBadly }
        when (val ending = run?.let { endingOf(it) }) {
            is Ending.Crash -> keep(run, ending)
            Ending.Unknown -> if (run.version == version) {
                lastTime = "stopped ${run.page?.let { "on $it" } ?: "before its first page"}, no error found"
            }
            Ending.Meant, null -> Unit
        }
        if (crash.value == null) crash.value = (read(toCome) ?: read(kept))?.report
        trying.delete()
    }

    private fun keep(run: LastRun, ending: Ending.Crash) {
        val at = ending.at ?: run.at
        val tv = device()
        val facts = Facts(
            run.version, tv.tv, tv.android, tv.bits, run.freeMb, tv.totalMb, run.page, run.seconds, localTime(at), lastTime = null,
        )
        val found = Kept(kindOf(run, ending.trace), Report(links().of(facts, ending.trace), Instant.ofEpochMilli(at)))
        crash.value = found.report
        writing {
            if (trying.exists() || found.kind in kindsSeen()) {
                toCome.delete()
                kept.writeText(found.text)
            } else {
                toCome.writeText(found.text)
            }
        }
    }

    override suspend fun toShow(): Report? {
        if (!waiting) return null
        val report = withTimeoutOrNull(MOST) {
            looked.await()
            background.async { read(toCome)?.report?.takeIf { writing { trying.writeText("") } } }.await()
        }
        waiting = report != null
        return report
    }

    override fun shown(report: Report) {
        waiting = false
        background.launch {
            seenNow(toCome)
            trying.delete()
        }
    }

    override suspend fun now(): Report {
        looked.await()
        return background.async {
            val tv = device()
            val facts = Facts(version, tv.tv, tv.android, tv.bits, tv.freeMb, tv.totalMb, page = null, secondsIn = null, localTime(clock()), lastTime)
            Report(links().of(facts, trace = null), crashedAt = null)
        }.await()
    }

    private fun seenNow(file: File) {
        val one = read(file)
        writing {
            if (one != null) {
                seen.writeText((kindsSeen() + one.kind).takeLast(MOST_KINDS).joinToString("\n"))
                kept.writeText(one.text)
            }
            file.delete()
        }
    }

    private fun kindsSeen(): List<String> = if (seen.exists()) seen.readLines() else emptyList()

    /** Whether it could be: a disk may be full. */
    private inline fun writing(what: () -> Unit): Boolean = try {
        folder.mkdirs()
        what()
        true
    } catch (_: IOException) {
        false
    }

    private companion object {
        val MOST = 1.seconds
        const val MOST_KINDS = 50
    }
}

/** On the screen to its end, or with an error. */
internal val LastRun.endedBadly get() = onScreen || trace != null

private fun localTime(at: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(at), ZoneId.systemDefault())

/** The same error in the same place, in the same version. What it says of itself changes: which index, how many bytes. */
private fun kindOf(run: LastRun, trace: Trace): String {
    val place = trace.lines.firstOrNull { it.startsWith("at ") }.orEmpty()
    return "${run.version} ${trace.lines.first().substringBefore(": ")} $place".trim()
}

/** A crash as it is written down: its [kind], when, and the link, which has all the rest. */
private class Kept(val kind: String, val report: Report) {
    val text get() = "$FORM\n$kind\n${report.crashedAt?.toEpochMilli()}\n${report.link}"
}

private const val FORM = "1"

private fun read(file: File): Kept? = runCatching {
    val (form, kind, at, link) = file.readLines()
    if (form == FORM) Kept(kind, Report(link, Instant.ofEpochMilli(at.toLong()))) else null
}.getOrNull()

/** The reports of the app whose [run] this is, of the [version] that runs. */
fun reportsOf(context: Context, run: RunWatch, version: String): Reports {
    val endings = AndroidEndings(context)
    return AndroidReports(
        folder = reportFolder(context),
        before = run.notes.before,
        version = version,
        device = {
            val memory = memoryOf(context)
            Device(
                tv = "${Build.MANUFACTURER} ${Build.MODEL}", android = Build.VERSION.RELEASE, bits = if (Process.is64Bit()) 64 else 32,
                freeMb = memory.availMem.inMb(), totalMb = memory.totalMem.inMb(),
            )
        },
        endingOf = endings::of,
        links = { ReportLinks(context.assets.open("words-1.txt").use { it.readBytes() }) },
        clock = System::currentTimeMillis,
        background = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1)),
    )
}
