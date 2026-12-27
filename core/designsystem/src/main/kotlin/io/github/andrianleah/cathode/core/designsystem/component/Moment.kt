package io.github.andrianleah.cathode.core.designsystem.component

import android.icu.text.DateFormat
import android.icu.util.TimeZone
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import android.text.format.DateFormat as DeviceFormat

/** The day of [at] with its month in words, as the language Cathode speaks writes the two: "December 27". */
@Composable
fun dayOf(at: Instant): String = at.written("MMMMd", LocalConfiguration.current.locales[0])

/** The time of [at], of 12 or 24 hours as the TV has its clock. */
@Composable
fun timeOf(at: Instant): String =
    at.written(if (DeviceFormat.is24HourFormat(LocalContext.current)) "Hmm" else "hmm", LocalConfiguration.current.locales[0])

private fun Instant.written(parts: String, language: Locale): String = DateFormat.getInstanceForSkeleton(parts, language)
    .apply { timeZone = TimeZone.getTimeZone(ZoneId.systemDefault().id) }
    .format(Date.from(this))
