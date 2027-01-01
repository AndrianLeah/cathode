package io.github.andrianleah.cathode.feature.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Report
import io.github.andrianleah.cathode.core.model.Reports

/**
 * The [app], and before it, where that is [wanted], the report of a crash that hasn't been shown. Until it is left nothing
 * of the app begins: what crashed may be what comes first. With nothing to look for the app is there at once. While it
 * looks nothing is drawn, and the window shows through, with the opening's picture; the report stands on black of its own.
 */
@Composable
fun BeforeAll(reports: Reports, wanted: Boolean, app: @Composable () -> Unit) {
    // Android makes the screen again when what the TV is plugged into changes, and the phone may be about to read the code.
    var shows by rememberSaveable { mutableStateOf(false) }
    var waits by remember { mutableStateOf((wanted || shows) && reports.waiting) }
    if (!waits) {
        app()
        return
    }
    var report by remember { mutableStateOf<Report?>(null) }
    LaunchedEffect(Unit) {
        report = reports.toShow()
        shows = report != null
        waits = shows
    }
    report?.let { crash ->
        Box(Modifier.fillMaxSize().background(SysColor.background)) {
            ReportPage(
                crash, afterCrash = true, onShown = { reports.shown(crash) },
                onLeave = {
                    reports.left(crash)
                    shows = false
                    waits = false
                },
            )
        }
    }
}
