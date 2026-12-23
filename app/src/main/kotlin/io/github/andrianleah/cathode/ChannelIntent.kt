package io.github.andrianleah.cathode

import android.content.Context
import android.content.Intent
import android.os.Bundle
import io.github.andrianleah.cathode.core.model.Channel

private const val EXTRA_CHANNEL = "channel"

/** Goes back to the pages, which are under the player, to show [channel]'s: they stay as they were left. */
internal fun Context.pageOf(channel: Channel): Intent = Intent(this, MainActivity::class.java)
    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    .putExtra(
        EXTRA_CHANNEL,
        Bundle().apply {
            putString("id", channel.id)
            putString("title", channel.title)
            putString("subscribers", channel.subscribers)
            putString("picture", channel.pictureUrl)
        },
    )

/** The channel whose page is asked for, or null when none is: another app can send anything here. */
internal val Intent.channel: Channel?
    get() = getBundleExtra(EXTRA_CHANNEL)?.run {
        val id = getString("id")?.ifBlank { null } ?: return null
        Channel(id, getString("title").orEmpty(), getString("subscribers").orEmpty(), getString("picture"))
    }
