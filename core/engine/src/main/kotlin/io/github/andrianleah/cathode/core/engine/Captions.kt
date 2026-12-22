package io.github.andrianleah.cathode.core.engine

/**
 * What the captions say now. An automatic cue is a text that rolls: the phrase before, then the new one ("the lights
 * come" + "over the lake"), of which only the new one shows. Written captions show as they were written.
 */
internal class Captions {
    /** What the last cue that said something showed. */
    private var last = ""

    fun show(cues: List<String>, automatic: Boolean): String {
        val said = cues.flatMap(String::lines).map { line -> line.trim { it.isWhitespace() || it == ZERO_WIDTH } }
            .filter(String::isNotEmpty)
            .joinToString("\n")
        if (said.isEmpty()) return ""
        last = if (automatic) said.drop(repeated(last.flat(), said.flat())).trim().ifEmpty { said } else said
        return last
    }

    fun clear() {
        last = ""
    }

    /**
     * How much of [cue] says again what [last] ends with. That is the whole of it, once one phrase shows at a time;
     * the first cue after a jump shows two, and then two words that agree are enough, but one can be by chance.
     */
    private fun repeated(last: String, cue: String): Int {
        val starts = last.indices.filter { it == 0 || last[it - 1] == ' ' }
        return starts.map(last::substring).firstOrNull { end ->
            (end.length == last.length || ' ' in end) && cue.startsWith(end) && (cue.length == end.length || cue[end.length] == ' ')
        }?.length ?: 0
    }

    /** On one line, each letter where it was. */
    private fun String.flat() = replace('\n', ' ')

    private companion object {
        const val ZERO_WIDTH = '\u200B'
    }
}
