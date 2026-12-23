package io.github.andrianleah.cathode.core.designsystem.picture

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.bitmapFactoryMaxParallelism
import coil3.request.allowHardware

/**
 * Loads the pictures of the whole app. They stay in the app's own memory, and the drawing takes each to the graphics when
 * it has time: put there by themselves, as Android would rather have it, several at once held up all drawing for up to
 * 0.1 s on the Shield. They are read one at a time, so as to leave the processor to what moves.
 */
internal fun pictureLoader(context: PlatformContext): ImageLoader =
    ImageLoader.Builder(context).allowHardware(false).bitmapFactoryMaxParallelism(1).build()
