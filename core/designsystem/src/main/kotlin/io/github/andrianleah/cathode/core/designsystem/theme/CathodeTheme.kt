package io.github.andrianleah.cathode.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import coil3.compose.setSingletonImageLoaderFactory
import io.github.andrianleah.cathode.core.designsystem.picture.pictureLoader
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/**
 * Cathode's look for Material's components: the tokens' colours, shapes and type, with the Expressive springs. Text keeps
 * the drawings' size whatever the TV's text scale is: they are made for a room's distance, and every line has its place.
 * Everything runs from left to right on every TV, as the remote's keys do: no language of Cathode's runs the other way.
 * Pictures come from one loader, the [pictureLoader].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CathodeTheme(content: @Composable () -> Unit) {
    setSingletonImageLoaderFactory(::pictureLoader)
    CompositionLocalProvider(
        LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f),
        LocalLayoutDirection provides LayoutDirection.Ltr,
    ) {
        MaterialTheme(
            colorScheme = COLOURS,
            motionScheme = MotionScheme.expressive(),
            shapes = SHAPES,
            typography = TYPOGRAPHY,
            content = content,
        )
    }
}

private val COLOURS = darkColorScheme(
    background = SysColor.background,
    error = SysColor.error,
    errorContainer = SysColor.errorContainer,
    inverseOnSurface = SysColor.inverseOnSurface,
    inversePrimary = SysColor.inversePrimary,
    inverseSurface = SysColor.inverseSurface,
    onBackground = SysColor.onBackground,
    onError = SysColor.onError,
    onErrorContainer = SysColor.onErrorContainer,
    onPrimary = SysColor.onPrimary,
    onPrimaryContainer = SysColor.onPrimaryContainer,
    onSecondary = SysColor.onSecondary,
    onSecondaryContainer = SysColor.onSecondaryContainer,
    onSurface = SysColor.onSurface,
    onSurfaceVariant = SysColor.onSurfaceVariant,
    onTertiary = SysColor.onTertiary,
    onTertiaryContainer = SysColor.onTertiaryContainer,
    outline = SysColor.outline,
    outlineVariant = SysColor.outlineVariant,
    primary = SysColor.primary,
    primaryContainer = SysColor.primaryContainer,
    scrim = SysColor.scrim,
    secondary = SysColor.secondary,
    secondaryContainer = SysColor.secondaryContainer,
    surface = SysColor.surface,
    surfaceBright = SysColor.surfaceBright,
    surfaceContainer = SysColor.surfaceContainer,
    surfaceContainerHigh = SysColor.surfaceContainerHigh,
    surfaceContainerHighest = SysColor.surfaceContainerHighest,
    surfaceContainerLow = SysColor.surfaceContainerLow,
    surfaceContainerLowest = SysColor.surfaceContainerLowest,
    surfaceDim = SysColor.surfaceDim,
    surfaceTint = SysColor.surfaceTint,
    surfaceVariant = SysColor.surfaceVariant,
    tertiary = SysColor.tertiary,
    tertiaryContainer = SysColor.tertiaryContainer,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val SHAPES = Shapes(
    extraSmall = RoundedCornerShape(Corner.extraSmall),
    small = RoundedCornerShape(Corner.small),
    medium = RoundedCornerShape(Corner.medium),
    large = RoundedCornerShape(Corner.large),
    largeIncreased = RoundedCornerShape(Corner.largeIncreased),
    extraLarge = RoundedCornerShape(Corner.extraLarge),
    extraLargeIncreased = RoundedCornerShape(Corner.extraLargeIncreased),
    extraExtraLarge = RoundedCornerShape(Corner.extraExtraLarge),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val TYPOGRAPHY = Typography(
    displayLarge = Type.displayLarge,
    displayMedium = Type.displayMedium,
    displaySmall = Type.displaySmall,
    headlineLarge = Type.headlineLarge,
    headlineMedium = Type.headlineMedium,
    headlineSmall = Type.headlineSmall,
    titleLarge = Type.titleLarge,
    titleMedium = Type.titleMedium,
    titleSmall = Type.titleSmall,
    bodyLarge = Type.bodyLarge,
    bodyMedium = Type.bodyMedium,
    bodySmall = Type.bodySmall,
    labelLarge = Type.labelLarge,
    labelMedium = Type.labelMedium,
    labelSmall = Type.labelSmall,
    displayLargeEmphasized = Type.displayLargeEmphasized,
    displayMediumEmphasized = Type.displayMediumEmphasized,
    displaySmallEmphasized = Type.displaySmallEmphasized,
    headlineLargeEmphasized = Type.headlineLargeEmphasized,
    headlineMediumEmphasized = Type.headlineMediumEmphasized,
    headlineSmallEmphasized = Type.headlineSmallEmphasized,
    titleLargeEmphasized = Type.titleLargeEmphasized,
    titleMediumEmphasized = Type.titleMediumEmphasized,
    titleSmallEmphasized = Type.titleSmallEmphasized,
    bodyLargeEmphasized = Type.bodyLargeEmphasized,
    bodyMediumEmphasized = Type.bodyMediumEmphasized,
    bodySmallEmphasized = Type.bodySmallEmphasized,
    labelLargeEmphasized = Type.labelLargeEmphasized,
    labelMediumEmphasized = Type.labelMediumEmphasized,
    labelSmallEmphasized = Type.labelSmallEmphasized,
)
