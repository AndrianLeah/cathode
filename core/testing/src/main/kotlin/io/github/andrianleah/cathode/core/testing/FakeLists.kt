package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Lists
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf

/** An account's [lists], whichever are asked for, with their [videos] by the list's id: one without any there is empty. */
class FakeLists(private val lists: List<VideoList>, private val videos: Map<String, VideoRow> = emptyMap()) : Lists {
    /** How many times the lists have been asked for. */
    var asked = 0
        private set

    override val outdated = MutableSharedFlow<VideoList.Kind>(extraBufferCapacity = 1)

    override suspend fun channels(): List<VideoList> = lists.also { asked++ }
    override suspend fun library(): List<VideoList> = lists.also { asked++ }
    override fun videos(list: VideoList): Flow<List<VideoRow>> = flowOf(listOfNotNull(videos[list.id]))
}
