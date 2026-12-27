package io.github.andrianleah.cathode.feature.report

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.component.QrCode
import io.github.andrianleah.cathode.core.designsystem.component.Step
import io.github.andrianleah.cathode.core.designsystem.component.TextButton
import io.github.andrianleah.cathode.core.designsystem.component.dayOf
import io.github.andrianleah.cathode.core.designsystem.component.timeOf
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Report
import io.github.andrianleah.cathode.core.model.Reports

/**
 * The code that takes a [report] to a phone, right [afterCrash] or from Settings; [onShown] when it is on the screen,
 * [onLeave] when it isn't wanted any more.
 */
@Composable
internal fun ReportPage(report: Report, afterCrash: Boolean, onShown: () -> Unit, onLeave: () -> Unit) {
    val leave = remember { FocusRequester() }
    LaunchedEffect(Unit) { leave.requestFocus() }
    BackHandler(onBack = onLeave)

    Row(
        Modifier.fillMaxSize().padding(start = Space.pageStart, end = Space.step16 * 2),
        Arrangement.spacedBy(Space.step16),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.step10)) {
            ExactText(
                stringResource(if (afterCrash) R.string.report_crashed else R.string.report_name),
                Type.headlineLargeEmphasized, SysColor.onSurface, maxLines = Int.MAX_VALUE,
            )
            Column(verticalArrangement = Arrangement.spacedBy(Space.step6)) {
                Step(1, stringResource(R.string.report_scan))
                Step(2, stringResource(if (report.crashedAt == null) R.string.report_write else R.string.report_send))
            }
            ExactText(note(report, afterCrash), Type.bodyMedium, SysColor.onSurfaceVariant, maxLines = Int.MAX_VALUE)
            TextButton(
                stringResource(if (afterCrash) R.string.report_continue else R.string.report_done), onLeave,
                Modifier.focusRequester(leave),
            )
        }
        QrCode(report.link, size = Size.qrReport, compact = true, onShown = onShown)
    }
}

/** What the report has, and what it never has. */
@Composable
private fun note(report: Report, afterCrash: Boolean): String {
    val at = report.crashedAt
    return when {
        afterCrash -> stringResource(R.string.report_note_crashed)
        at != null -> stringResource(R.string.report_note_last, dayOf(at), timeOf(at))
        else -> stringResource(R.string.report_note_none)
    }
}

/** From Settings: the last crash, or, without one, what can be said for any other problem. */
@Composable
internal fun FromSettings(reports: Reports, onLeave: () -> Unit) {
    val last by reports.last.collectAsStateWithLifecycle()
    val none by produceState<Report?>(null) { value = reports.now() }
    val crash = last
    val report = crash ?: none ?: return
    key(report) {
        ReportPage(report, afterCrash = false, onShown = { if (crash != null) reports.shown(crash) }, onLeave)
    }
}
