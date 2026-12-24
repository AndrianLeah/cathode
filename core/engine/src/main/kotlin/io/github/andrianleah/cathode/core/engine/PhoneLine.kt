package io.github.andrianleah.cathode.core.engine

import android.util.Log
import com.liskovsoft.googlecommon.common.helpers.RetrofitHelper
import com.liskovsoft.mediaserviceinterfaces.data.Command
import com.liskovsoft.sharedutils.rx.RxHelper
import com.liskovsoft.youtubeapi.lounge.BindParams
import com.liskovsoft.youtubeapi.lounge.LoungeService
import com.liskovsoft.youtubeapi.lounge.models.commands.CommandItem
import com.liskovsoft.youtubeapi.lounge.models.commands.CommandList
import com.liskovsoft.youtubeapi.service.data.YouTubeCommand as EngineCommand
import io.reactivex.Observable
import io.reactivex.ObservableEmitter
import okhttp3.Call
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import retrofit2.Converter
import java.io.BufferedReader
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * The line on which the phones' commands come. The engine's own (LoungeService.startListening) asks again without a
 * pause while there is no network, thousands of times a second; ends for good on an answer that it does not expect; and
 * writes who casts, and what, in the log. This one opens the same line in its place; what the engine sends the phones
 * goes on from its LoungeService, which is told of the line. What it needs of that class is private: hence the
 * reflection, and PhoneLineTest, which fails when an engine of another version has it otherwise.
 */
internal class PhoneLine(
    // The service says something every half a minute or so: after a minute without a word the line is dead.
    private val client: OkHttpClient = OkHttpClient.Builder().readTimeout(1, TimeUnit.MINUTES).build(),
    /** For so many ms, or until the network is back: then true. */
    private val rest: (Long) -> Boolean,
) {
    /** The engine's own client, which is closed to other modules. */
    private val engine by lazy { RetrofitHelper.buildRetrofit(object : Converter.Factory() {}).callFactory() }
    private val words = RetrofitHelper.adaptJsonPathSkip<CommandList>(CommandList::class.java)

    /** On the main thread, for as long as anybody hears them. */
    fun commands(): Observable<Command> = RxHelper.createLong { Holding(it).hold() }

    private inner class Holding(private val listener: ObservableEmitter<Command>) {
        // Made on the line's own thread, as the engine does: it may ask the network.
        private val lounge by lazy { LoungeService.instance() }
        @Volatile private var asking: Call? = null

        fun hold() {
            listener.setCancellable { asking?.cancel() }
            var failures = 0
            while (!listener.isDisposed) {
                failures = if (listen()) 0 else failures + 1
                try {
                    if (!listener.isDisposed && rest((REST_MS shl failures.coerceAtMost(4)).coerceAtMost(LONGEST_REST_MS))) failures = 0
                } catch (_: InterruptedException) {
                    // Nobody listens any longer.
                }
            }
        }

        /** Until the line ends. Whether it was open at all. */
        private fun listen(): Boolean {
            var open = false
            try {
                INIT.invoke(lounge)
                val line = open()
                if (line == null) TOKEN.set(lounge, null) // It may be of no use any longer: the next time has another.
                line?.use {
                    open = true
                    hear(it.body!!.charStream().buffered())
                }
            } catch (e: Exception) {
                val cause = generateSequence<Throwable>(e) { it.cause }.last()
                if (!listener.isDisposed) Log.w("CathodeCasting", "The line to the phones is down: ${cause.javaClass.simpleName}")
            }
            return open
        }

        private fun open(): Response? {
            val name = NAME.get(lounge) as String?
            val device = DEVICE.get(lounge) as String?
            val token = TOKEN.get(lounge) as String? ?: return null
            val secret = SECRET.get(lounge) as String?
            val address = BindParams.BIND_DATA_URL.toHttpUrl().newBuilder().addQueryParameter("name", name)
                .addQueryParameter("id", device).addQueryParameter("loungeIdToken", token).addQueryParameter("screenIdSecret", secret)
            val session = engine
                .ask(Request.Builder().url(address.build()).post(FormBody.Builder().add("count", "0").build()).build())
                ?.use { it.body!!.string().substringAfter('\n') } ?: return null
            val parts = JSONArray(session).run { (0 until length()).map { getJSONArray(it).getJSONArray(1) } }.associate { it.getString(0) to it.optString(1) }
            val id = parts.getValue(CommandItem.TYPE_SESSION_ID)
            val group = parts.getValue(CommandItem.TYPE_G_SESSION_ID)
            SESSION.set(lounge, id)
            GROUP.set(lounge, group)
            return client.ask(Request.Builder().url(BindParams.createBindRpcUrl(name, device, token, secret, id, group)).build())
        }

        private fun Call.Factory.ask(request: Request): Response? {
            val call = newCall(request).also { asking = it }
            if (listener.isDisposed) throw IOException()
            return call.execute().let { if (it.isSuccessful) it else null.apply { it.close() } }
        }

        /** The service writes a list at a time, its length first, over some lines; the last has only the bracket that closes it. */
        private fun hear(line: BufferedReader) {
            val list = StringBuilder()
            while (true) {
                val part = line.readLine() ?: return
                if (TOKEN.get(lounge) == null) return // A new code has been made, which counts from the next opening.
                list.append(part).append('\n')
                if (part != "]" || list.endsWith("\"noop\"]\n]\n")) continue
                (words.read(list.toString().byteInputStream())?.commands.orEmpty()).forEach(::tell)
                list.clear()
            }
        }

        private fun tell(item: CommandItem) {
            val command = try {
                UPDATE.invoke(lounge, item)
                EngineCommand.from(item)
            } catch (e: Exception) {
                Log.w("CathodeCasting", "A phone says what is not understood: ${e.javaClass.simpleName}")
                return
            }
            listener.onNext(command)
        }
    }

    private companion object {
        const val REST_MS = 3_000L
        const val LONGEST_REST_MS = 30_000L

        val INIT = LoungeService::class.java.getDeclaredMethod("initConstants").apply { isAccessible = true }
        val UPDATE = LoungeService::class.java.getDeclaredMethod("updateData", CommandItem::class.java).apply { isAccessible = true }
        val NAME = part("mScreenName")
        val DEVICE = part("mDeviceId")
        val TOKEN = part("mLoungeToken")
        val SECRET = part("mScreenIdSecret")
        val SESSION = part("mSessionId")
        val GROUP = part("mGSessionId")

        fun part(name: String) = LoungeService::class.java.getDeclaredField(name).apply { isAccessible = true }
    }
}
