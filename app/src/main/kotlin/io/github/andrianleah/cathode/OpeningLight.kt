// Written by design/opening/light.py with the rest of the opening: change it there, not here.
package io.github.andrianleah.cathode

/**
 * One of the opening's lights, whose rays come from [sourceX], [sourceY], outside the screen. Its sharp side leaves from
 * there at [side] degrees, with the dark beside it, on the side the beam turns to: by [turn] degrees as the opening leaves.
 */
internal class OpeningBeam(val picture: Int, val sourceX: Float, val sourceY: Float, val side: Float, val turn: Float)

/** The opening's light: what design/opening/light.py computed its pictures with. */
internal object OpeningLight {
    /** The screen these numbers are for, and how far the lights' pictures reach past it on every side. */
    const val WIDTH = 1920f
    const val HEIGHT = 1080f
    const val PAD = 320f

    val beams = listOf(
        OpeningBeam(R.drawable.opening_steep, 353.5f, -220.32f, 90f, 58.07f),
        OpeningBeam(R.drawable.opening_flat, 1824.57f, 1191f, -150f, 62f),
        OpeningBeam(R.drawable.opening_rising, -192.1f, 1053.32f, -30f, 37.91f),
    )
}
