package io.github.andrianleah.cathode.core.designsystem.token

import androidx.annotation.FontRes
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import io.github.andrianleah.cathode.core.designsystem.R

/** The two typefaces, by the names the tokens give them; each file keeps only its weight axis (design/fonts/trim.py). */
internal enum class Typeface(@param:FontRes private val file: Int) {
    BricolageGrotesque(R.font.bricolage_grotesque),
    GoogleSansFlex(R.font.google_sans_flex),
    ;

    private val families = mutableMapOf<Int, FontFamily>()

    /** One family per weight, shared by the styles that use it, so Android loads each once. */
    @OptIn(ExperimentalTextApi::class)
    fun family(weight: Int): FontFamily = families.getOrPut(weight) {
        FontFamily(
            Font(file, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight))),
        )
    }
}

/**
 * The style of a type token (`Type`, generated from design/tokens.json), its sizes in sp, with the letters in the
 * middle of the line. Android makes a line taller when its letters need it: `ExactText` holds it to [lineHeight].
 */
internal fun textStyle(typeface: Typeface, weight: Int, size: Float, lineHeight: Float, tracking: Float) = TextStyle(
    fontFamily = typeface.family(weight),
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)
