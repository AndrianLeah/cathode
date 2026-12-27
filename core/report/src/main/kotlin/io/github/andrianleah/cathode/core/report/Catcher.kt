package io.github.andrianleah.cathode.core.report

/** Writes down an error that nobody caught, then leaves it to whoever closed the app for it until now. */
class Catcher(private val notes: RunNotes, private val freeMb: () -> Int) {
    fun install() {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                notes.crashed(error.trace(), runCatching(freeMb).getOrDefault(0))
            } catch (_: Throwable) {
                // No memory even for this. The app closes all the same.
            }
            before?.uncaughtException(thread, error)
        }
    }
}
