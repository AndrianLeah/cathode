package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.component.RailItem

/** The rail's items as drawing 38 has them, with nobody signed in. */
object RailSamples {
    val english = items("Sign in", "Search", "Home", "Subscriptions", "Live", "Library", "Settings")

    /** Drawing 40's, the longest labels. */
    val german = items("Anmelden", "Suche", "Startseite", "Abonnements", "Live", "Mediathek", "Einstellungen")

    private fun items(signIn: String, search: String, home: String, subscriptions: String, live: String, library: String,
        settings: String) = listOf(
        RailItem(signIn, R.drawable.symbol_person_add, R.drawable.symbol_person_add_filled),
        RailItem(search, R.drawable.symbol_search, R.drawable.symbol_search_filled),
        RailItem(home, R.drawable.symbol_home, R.drawable.symbol_home_filled),
        RailItem(subscriptions, R.drawable.symbol_subscriptions, R.drawable.symbol_subscriptions_filled),
        RailItem(live, R.drawable.symbol_live_tv, R.drawable.symbol_live_tv_filled),
        RailItem(library, R.drawable.symbol_video_library, R.drawable.symbol_video_library_filled),
        RailItem(settings, R.drawable.symbol_settings, R.drawable.symbol_settings_filled),
    )
}
