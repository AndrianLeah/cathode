package io.github.andrianleah.cathode.core.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class CaptionsTest {
    private val captions = Captions()

    private fun automatic(vararg cues: String) = captions.show(cues.toList(), automatic = true)
    private fun written(vararg cues: String) = captions.show(cues.toList(), automatic = false)

    @Test
    fun `automatic captions say each phrase again before the next one, and each shows once`() {
        // As the engine's player sends them: the phrase before, a space, the new one.
        assertEquals("the lights come", automatic("the lights come "))
        assertEquals("over the lake", automatic("the lights come over the lake"))
        assertEquals("over the lake", automatic("over the lake "))
        assertEquals("and then they", automatic("over the lake and then they"))
        assertEquals("go away", automatic("and then they go away"))
    }

    @Test
    fun `automatic captions on two lines are the same`() {
        assertEquals("a", automatic("a\n"))
        assertEquals("b", automatic("a\nb"))
        assertEquals("c", automatic("b\nc"))
    }

    @Test
    fun `captions turned on in the middle of two phrases show both, then each once`() {
        assertEquals("the lights come over the lake", automatic("the lights come over the lake"))
        assertEquals("and then they", automatic("over the lake and then they"))
    }

    @Test
    fun `a pause between two automatic cues does not bring the old phrase back`() {
        automatic("over the lake")
        assertEquals("", automatic())
        assertEquals("and then they", automatic("over the lake and then they"))
    }

    @Test
    fun `the same words said again are shown again`() {
        assertEquals("no", automatic("no"))
        assertEquals("no", automatic("no"))
        automatic("yes no")
        assertEquals("no", automatic("no "))
    }

    @Test
    fun `a phrase is not cut where it only begins like the last one, or with its last word`() {
        automatic("we saw the")
        assertEquals("the lights", automatic("the lights"))
        assertEquals("the lightship is there", automatic("the lightship is there"))
    }

    @Test
    fun `an automatic cue with nothing of the last one is whole`() {
        automatic("a\nb")
        assertEquals("c\nd", automatic("c\nd"))
    }

    @Test
    fun `written captions stay as they were written`() {
        assertEquals("Yes.", written("Yes."))
        assertEquals("Yes.\nI said so.", written("Yes.\nI said so."))
    }

    @Test
    fun `two cues at a time are two lines, without blank ones`() {
        assertEquals("- Who is it?\n- Me.", written("- Who is it?", "- Me."))
        assertEquals("a\nb", written(" a \n\n", "\n", "b\u200B "))
    }

    @Test
    fun `a new video starts without the old one's`() {
        automatic("over the lake")
        captions.clear()
        assertEquals("over the lake and then they", automatic("over the lake and then they"))
    }
}
