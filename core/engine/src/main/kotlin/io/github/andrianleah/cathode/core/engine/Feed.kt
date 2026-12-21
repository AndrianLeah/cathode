package io.github.andrianleah.cathode.core.engine

data class FeedVideo(val videoId: String, val title: String, val channel: String, val isLive: Boolean)

data class FeedRow(val title: String, val videos: List<FeedVideo>)
