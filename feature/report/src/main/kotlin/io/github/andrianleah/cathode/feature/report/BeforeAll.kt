package io.github.andrianleah.cathode.feature.report

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.andrianleah.cathode.core.model.Report
import io.github.andrianleah.cathode.core.model.Reports

/**
 * The [app], and before it, where that is [wanted], the report of a crash that hasn't been shown. Until it is left nothing
 * of the app begins: what crashed may be what comes first. With nothing to look for the app is there at once.
 */
@Composable
fun BeforeAll(reports: Reports, wanted: Boolean, app: @Composable () -> Unit) {
    var looking by remember { mutableStateOf(wanted && reports.waiting) }
    var report by remember { mutableStateOf<Report?>(null) }
    if (looking) {
        LaunchedEffect(Unit) {
            report = reports.toShow()
            looking = false
        }
        return
    }
    when (val crash = report) {
        null -> app()
        else -> ReportPage(
            crash, afterCrash = true, onShown = { reports.shown(crash) },
            onLeave = {
                reports.shown(crash) // Its code may not be there yet.
                report = null
            },
        )
    }
}
