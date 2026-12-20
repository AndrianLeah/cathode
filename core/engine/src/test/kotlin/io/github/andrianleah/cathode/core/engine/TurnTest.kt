package io.github.andrianleah.cathode.core.engine

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TurnTest {
    private val turn = Turn<String>()

    @Test
    fun `the newest screen has the turn`() {
        turn.take("old")
        turn.take("new")

        assertTrue(turn.isHeldBy("new"))
        assertFalse(turn.isHeldBy("old"))
    }

    @Test
    fun `an old screen that leaves late does not take the turn from the new one`() {
        // Back on a player, then another video at once: the old screen's onStop and onDestroy come after the new
        // screen's onCreate.
        turn.take("old")
        turn.take("new")
        turn.leave("old")

        assertTrue(turn.isHeldBy("new"))
    }

    @Test
    fun `the turn is free once its holder leaves`() {
        turn.take("only")
        turn.leave("only")

        assertFalse(turn.isHeldBy("only"))
    }
}
