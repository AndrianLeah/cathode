package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.Flow

/**
 * The pages of video rows. Each emission is the whole page so far, as the service sends it in parts, and rows are only
 * ever added. A page without a single row is one empty list; an error ends the flow with it.
 */
interface Feeds {
    fun home(): Flow<List<VideoRow>>
    fun live(): Flow<List<VideoRow>>
}
