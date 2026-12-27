package io.github.andrianleah.cathode.feature.search

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale

/** What Android gives as the loudness of a silent room and of a voice close by, in dB. */
private const val SILENCE_DB = -2f
private const val VOICE_DB = 10f

/** The recogniser that Android has for every app, asked from the main thread, as it wants to be. */
internal class AndroidEar(private val context: Context) : Ear {
    override val isThere: Boolean by lazy { SpeechRecognizer.isRecognitionAvailable(context) }

    override val mayListen: Boolean
        get() = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    override fun listen(): Flow<Heard> = callbackFlow {
        val recogniser = SpeechRecognizer.createSpeechRecognizer(context)
        recogniser.setRecognitionListener(
            object : RecognitionListener {
                override fun onRmsChanged(rmsdB: Float) {
                    val share = (rmsdB - SILENCE_DB) / (VOICE_DB - SILENCE_DB)
                    trySend(Heard.Level(if (share.isNaN()) 0f else share.coerceIn(0f, 1f))) // A layer goes by it.
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    // Between two words it may have none.
                    partialResults.words()?.let { trySend(Heard.SoFar(it)) }
                }

                override fun onResults(results: Bundle?) {
                    trySend(Heard.All(results.words().orEmpty()))
                    channel.close()
                }

                override fun onError(error: Int) {
                    Log.w("CathodeSearch", "Nothing heard: error $error")
                    channel.close(Deaf(why(error)))
                }

                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            },
        )
        recogniser.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag()) // Cathode's, whatever the TV's.
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true),
        )
        awaitClose { recogniser.destroy() }
    }

    /** The likeliest of what may have been said. */
    private fun Bundle?.words(): String? =
        this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf(String::isNotBlank)

    private fun why(error: Int): Deaf.Why = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> Deaf.Why.NotUnderstood
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> Deaf.Why.Offline
        else -> Deaf.Why.Broken
    }
}
