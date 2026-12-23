package io.github.andrianleah.cathode.feature.search

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.transformLatest

/** Listens with [ear], for what a search is to be. */
internal class Listener(private val ear: Ear) {
    private val soFar = MutableStateFlow("")

    /** What was understood up to now. */
    val words: StateFlow<String> = soFar.asStateFlow()
    private val loud = MutableStateFlow(0f)

    /** How loud it is, from 0 to 1. */
    val level: StateFlow<Float> = loud.asStateFlow()
    private val enough = MutableSharedFlow<Heard>(extraBufferCapacity = 1)

    /** Waits for no more words, if there are any. */
    fun enough() {
        if (words.value.isNotBlank()) enough.tryEmit(Heard.All(words.value))
    }

    /**
     * Returns what was said, or throws a [Deaf]. When nothing new is understood for ten seconds, what there is then is all:
     * a recogniser may never say so. One that understood nothing at its end does not take back what it had [words] for.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun listen(): String {
        soFar.value = ""
        loud.value = 0f
        val silence = soFar.transformLatest<String, Heard> { words ->
            delay(SILENCE_MS)
            emit(Heard.All(words))
        }
        val all = try {
            merge(ear.listen(), silence, enough).onEach { heard ->
                when (heard) {
                    is Heard.Level -> loud.value = heard.share
                    is Heard.SoFar -> soFar.value = heard.words
                    is Heard.All -> Unit
                }
            }.filterIsInstance<Heard.All>().first().words
        } catch (deaf: Deaf) {
            if (deaf.why == Deaf.Why.NotUnderstood) "" else throw deaf
        }
        return all.ifBlank { words.value }.ifBlank { throw Deaf(Deaf.Why.NotUnderstood) }
    }

    private companion object {
        const val SILENCE_MS = 10_000L
    }
}
