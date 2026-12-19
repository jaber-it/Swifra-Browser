package com.swifra.browser.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val SwifraDarkColorScheme = darkColorScheme(
    primary = AuroraCyan,
    onPrimary = AuroraCyanInk,
    primaryContainer = ObsidianSurfaceRaised,
    onPrimaryContainer = AuroraCyan,
    secondary = AuroraBlue,
    onSecondary = PureWhite,
    secondaryContainer = ObsidianSurface,
    onSecondaryContainer = IceWhite,
    tertiary = AuroraIndigo,
    onTertiary = PureWhite,
    tertiaryContainer = IncognitoSurface,
    onTertiaryContainer = IceWhite,
    background = ObsidianBase,
    onBackground = IceWhite,
    surface = ObsidianSurface,
    onSurface = IceWhite,
    surfaceVariant = ObsidianSurfaceRaised,
    onSurfaceVariant = Slate400,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = Rose500,
    onError = PureWhite,
    errorContainer = RoseContainerDark,
    onErrorContainer = Rose500,
)

val SwifraAmoledColorScheme = SwifraDarkColorScheme.copy(
    background = ObsidianBlack,
    surface = ObsidianBase,
    surfaceVariant = ObsidianSurface,
    outline = ObsidianSurfaceRaised,
)

val SwifraLightColorScheme = lightColorScheme(
    primary = AuroraCyanDeep,
    onPrimary = PureWhite,
    primaryContainer = Slate100,
    onPrimaryContainer = AuroraCyanDeep,
    secondary = AuroraBlueDeep,
    onSecondary = PureWhite,
    secondaryContainer = Slate100,
    onSecondaryContainer = Slate900,
    tertiary = AuroraIndigoDeep,
    onTertiary = PureWhite,
    tertiaryContainer = Slate100,
    onTertiaryContainer = AuroraIndigoDeep,
    background = Slate50,
    onBackground = Slate900,
    surface = PureWhite,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate600,
    outline = Slate300,
    outlineVariant = Slate200,
    error = Rose600,
    onError = PureWhite,
    errorContainer = RoseContainerLight,
    onErrorContainer = Rose600,
)

val SwifraShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun SwifraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoledDark: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val dynamic = if (darkTheme) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
            if (darkTheme && amoledDark) {
                dynamic.copy(background = ObsidianBlack, surface = ObsidianBase)
            } else {
                dynamic
            }
        }
        darkTheme && amoledDark -> SwifraAmoledColorScheme
        darkTheme -> SwifraDarkColorScheme
        else -> SwifraLightColorScheme
    }

    val extendedColors = when {
        darkTheme && amoledDark -> AmoledSwifraExtendedColors
        darkTheme -> DarkSwifraExtendedColors
        else -> LightSwifraExtendedColors
    }

    val reducedMotion = rememberSystemReducedMotion()

    CompositionLocalProvider(
        LocalSwifraColors provides extendedColors,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SwifraTypography,
            shapes = SwifraShapes,
            content = content,
        )
    }
}

/**
 * Convenience accessor for Swifra's extended design tokens.
 */
object SwifraTheme {
    val colors: SwifraExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSwifraColors.current

    val reducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current
}
