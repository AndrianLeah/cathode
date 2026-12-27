package io.github.andrianleah.cathode.feature.search

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog
import org.robolectric.shadows.ShadowSpeechRecognizer
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Android's recogniser as an [Ear]. */
@RunWith(RobolectricTestRunner::class)
class AndroidEarTest {
    private val app = RuntimeEnvironment.getApplication() as Application
    private val ear = AndroidEar(app)
    private val heard = mutableListOf<Heard>()
    private var deaf: Deaf.Why? = null

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun listen(): Job = CoroutineScope(Dispatchers.Main.immediate).launch {
        ear.listen().catch { deaf = (it as Deaf).why }.collect { heard += it }
    }.also { idle() }

    private val recogniser: ShadowSpeechRecognizer get() = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())

    private fun said(vararg words: String) =
        Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(*words)) }

    @Test
    fun `it is there when Android has a recogniser`() {
        assertFalse(ear.isThere)
        val service = ComponentName("a.recogniser", "Service")
        shadowOf(app.packageManager).run {
            addOrUpdateService(ServiceInfo().apply { packageName = service.packageName; name = service.className })
            addIntentFilterForService(service, IntentFilter(RecognitionService.SERVICE_INTERFACE))
        }
        assertTrue(AndroidEar(app).isThere)
    }

    @Test
    fun `it may listen once Android lets it`() {
        assertFalse(ear.mayListen)
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        assertTrue(ear.mayListen)
    }

    @Test
    fun `it hears how loud it is, the words as they come and then all of them`() {
        val job = listen()
        assertTrue(recogniser.lastRecognizerIntent.getBooleanExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false))
        recogniser.run {
            triggerOnRmsChanged(-5f)
            triggerOnRmsChanged(4f)
            triggerOnRmsChanged(12f)
            triggerOnRmsChanged(Float.NaN) // What it says is the recogniser's own affair.
            triggerOnPartialResults(said(""))
            triggerOnPartialResults(said("cabin"))
            triggerOnResults(said("cabin in the snow", "cabin in this now"))
        }
        idle()
        assertEquals(
            listOf(Heard.Level(0f), Heard.Level(0.5f), Heard.Level(1f), Heard.Level(0f), Heard.SoFar("cabin"), Heard.All("cabin in the snow")),
            heard.toList(),
        )
        assertTrue(job.isCompleted)
        assertTrue(recogniser.isDestroyed)
    }

    @Test
    fun `it hears the language that Cathode speaks`() {
        val before = Locale.getDefault()
        for (tag in listOf("ru", "pt-BR")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            listen()
            assertEquals(tag, recogniser.lastRecognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        }
        Locale.setDefault(before)
    }

    private fun assertFails(why: Deaf.Why, error: Int) {
        deaf = null
        listen()
        recogniser.triggerOnError(error)
        idle()
        assertEquals(why, deaf, "Error $error")
        assertTrue(recogniser.isDestroyed)
    }

    @Test
    fun `it says why it hears nothing`() {
        assertFails(Deaf.Why.NotUnderstood, SpeechRecognizer.ERROR_NO_MATCH)
        assertFails(Deaf.Why.NotUnderstood, SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
        assertFails(Deaf.Why.Offline, SpeechRecognizer.ERROR_NETWORK)
        assertFails(Deaf.Why.Offline, SpeechRecognizer.ERROR_NETWORK_TIMEOUT)
        assertFails(Deaf.Why.Broken, SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
        assertFails(Deaf.Why.Broken, SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
    }

    @Test
    fun `left alone it lets the microphone go`() {
        val job = listen()
        CoroutineScope(Dispatchers.Main.immediate).launch { job.cancelAndJoin() }
        idle()
        assertTrue(recogniser.isDestroyed)
    }

    @Test
    fun `what it hears goes in no log`() {
        listen()
        recogniser.triggerOnPartialResults(said("cabin"))
        recogniser.triggerOnResults(said("cabin in the snow"))
        idle()
        assertFails(Deaf.Why.Broken, SpeechRecognizer.ERROR_CLIENT)
        assertEquals(emptyList(), ShadowLog.getLogs().filter { "cabin" in it.msg.orEmpty() }.map { it.msg })
    }
}
