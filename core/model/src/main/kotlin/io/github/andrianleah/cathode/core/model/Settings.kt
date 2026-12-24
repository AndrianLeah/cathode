package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.StateFlow

/** What the account in use has set, or this TV with nobody signed in. Each flow has it from the first moment. */
interface Settings {
    val language: StateFlow<Language>

    /** Four smaller cards in a row of Home, in place of three. */
    val compactHome: StateFlow<Boolean>

    /** The kinds of part that a video goes past by itself. */
    val skipped: StateFlow<Set<SegmentKind>>

    fun setLanguage(language: Language)
    fun setCompactHome(on: Boolean)
    fun setSkipped(kind: SegmentKind, on: Boolean)
}

/** The version of Cathode that is installed, as people read it. */
data class AppVersion(val name: String)
