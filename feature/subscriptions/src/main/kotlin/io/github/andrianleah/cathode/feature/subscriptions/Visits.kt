package io.github.andrianleah.cathode.feature.subscriptions

import android.content.Context
import android.content.res.Resources
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/** When somebody looked at the videos of all their channels, in ms, and which were there. */
internal data class Visit(val at: Long, val videos: Set<String>)

/** The last visits of each account, in the app's own storage. [now] is the time of day, in ms. */
internal class Visits(context: Context, private val now: () -> Long) {
    private val kept = context.getSharedPreferences("visits", Context.MODE_PRIVATE)

    /**
     * [account] looks at [videos] now. Returns their visit before this one: those less than half an hour apart are one, so
     * that what was new is still new for who comes right back.
     */
    fun begin(account: Account, videos: List<Video>): Visit? {
        val last = read(account, LAST)
        val before = if (last != null && age(last) < 30.minutes) read(account, BEFORE) else last
        kept.edit()
            .putString(key(account, BEFORE), before?.run { written() })
            .putString(key(account, LAST), Visit(now(), videos.take(MOST_VIDEOS).mapTo(mutableSetOf()) { it.id }).written())
            .apply()
        return before
    }

    fun age(visit: Visit): Duration = (now() - visit.at).milliseconds

    private fun key(account: Account, which: String) = "${account.id} $which"

    private fun Visit.written() = (listOf(at.toString()) + videos).joinToString(" ")

    /** One from the future is none: the TV's clock was wrong then, or is now. */
    private fun read(account: Account, which: String): Visit? {
        val parts = kept.getString(key(account, which), null)?.split(" ") ?: return null
        return parts.first().toLongOrNull()?.let { Visit(it, parts.drop(1).toSet()) }?.takeIf { it.at <= now() }
    }

    private companion object {
        const val LAST = "last"
        const val BEFORE = "before"

        /** What is new since the last visit is seldom more. */
        const val MOST_VIDEOS = 60
    }
}

/**
 * This row in two: what is new since [visit], then the rest under a [title]. The service says only how old a video is, as
 * in "2 days ago", so the rest begins with the first one that was there then; streams stay on top for as long as they are
 * on, and say nothing. With nothing new, or nothing that was there, it stays one.
 */
internal fun VideoRow.since(visit: Visit?, title: (Visit) -> String): List<VideoRow> {
    val known = visit?.videos.orEmpty()
    val rest = videos.indexOfFirst { it.badge != Badge.Live && it.id in known }
    if (visit == null || videos.take(rest.coerceAtLeast(0)).all { it.id in known }) return listOf(this)
    return listOf(VideoRow("", videos.take(rest)), VideoRow(title(visit), videos.drop(rest), next))
}

/** "Your last visit, 2 days ago". */
internal fun Resources.lastVisit(age: Duration): String {
    val (text, count) = when {
        age < 1.hours -> R.plurals.subscriptions_last_visit_minutes to age.inWholeMinutes
        age < 1.days -> R.plurals.subscriptions_last_visit_hours to age.inWholeHours
        age < 14.days -> R.plurals.subscriptions_last_visit_days to age.inWholeDays
        age < 60.days -> R.plurals.subscriptions_last_visit_weeks to age.inWholeDays / 7
        else -> R.plurals.subscriptions_last_visit_months to age.inWholeDays / 30
    }
    return getQuantityString(text, count.toInt(), count.toInt())
}
