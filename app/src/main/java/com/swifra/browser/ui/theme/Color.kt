package com.swifra.browser.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ============================================================================
// Primitive Palette — Obsidian & Aurora
// ============================================================================

// Obsidian Dark Neutrals
val ObsidianBlack = Color(0xFF000000)         // True AMOLED canvas
val ObsidianBase = Color(0xFF090D16)          // Default dark background
val ObsidianSurface = Color(0xFF131C31)       // Elevated chrome: omnibox, bottom bar, cards
val ObsidianSurfaceRaised = Color(0xFF1B2742) // Sheets, menus, active tab surface
val ObsidianOutline = Color(0xFF263554)       // 1dp hairline borders & dividers
val ObsidianOutlineSubtle = Color(0xFF1E2B45) // Subtle divider

// Aurora Brand Gradient
val AuroraCyan = Color(0xFF22D3EE)            // Primary accent (dark)
val AuroraCyanDeep = Color(0xFF0284C7)        // Primary accent (light, WCAG AA >= 4.5:1)
val AuroraCyanInk = Color(0xFF042F38)         // Ink on AuroraCyan
val AuroraBlue = Color(0xFF3B82F6)            // Mid-gradient & focus ring
val AuroraBlueDeep = Color(0xFF2563EB)        // Secondary accent (light)
val AuroraIndigo = Color(0xFF6366F1)          // Gradient end & incognito accent
val AuroraIndigoDeep = Color(0xFF4F46E5)      // Tertiary accent (light)

// Light Neutrals (Slate)
val Slate50 = Color(0xFFF8FAFC)               // Light background
val Slate100 = Color(0xFFEEF2F8)              // Light surface variant
val Slate200 = Color(0xFFE2E8F0)              // Light raised surface
val Slate300 = Color(0xFFCBD5E1)              // Light outline
val Slate400 = Color(0xFF94A3B8)              // Dark secondary ink
val Slate600 = Color(0xFF475569)              // Light secondary ink
val Slate900 = Color(0xFF0F172A)              // Light primary ink
val PureWhite = Color(0xFFFFFFFF)             // Light card surface & dark ink

// Dark Ink
val IceWhite = Color(0xFFF1F5F9)              // Dark primary ink (avoids pure white halation)

// Semantic Status
val Emerald500 = Color(0xFF10B981)            // Dark success
val Emerald600 = Color(0xFF059669)            // Light success
val EmeraldInk = Color(0xFF022C22)

val Amber500 = Color(0xFFF59E0B)              // Dark warning
val Amber600 = Color(0xFFD97706)              // Light warning
val AmberInk = Color(0xFF451A03)

val Rose500 = Color(0xFFF43F5E)               // Dark destructive
val Rose600 = Color(0xFFE11D48)               // Light destructive
val RoseContainerDark = Color(0xFF3B1220)
val RoseContainerLight = Color(0xFFFFE4E6)

// Incognito Surfaces
val IncognitoBase = Color(0xFF0E0B1D)
val IncognitoSurface = Color(0xFF1A1533)

/**
 * Signature Swifra Aurora gradient brush (#22D3EE -> #3B82F6 -> #6366F1).
 * Use for brand logo, page-load progress bar, and active focus accents.
 */
val SwifraAuroraBrush: Brush = Brush.linearGradient(
    colors = listOf(AuroraCyan, AuroraBlue, AuroraIndigo)
)

/**
 * Extended semantic color tokens not covered by Material 3's ColorScheme.
 */
@Immutable
data class SwifraExtendedColors(
    val auroraStart: Color,
    val auroraMid: Color,
    val auroraEnd: Color,
    val surfaceRaised: Color,
    val hairlineBorder: Color,
    val success: Color,
    val onSuccess: Color,
    val warning: Color,
    val onWarning: Color,
    val incognitoBase: Color,
    val incognitoSurface: Color,
    val incognitoAccent: Color,
    val isAmoled: Boolean,
)

val DarkSwifraExtendedColors = SwifraExtendedColors(
    auroraStart = AuroraCyan,
    auroraMid = AuroraBlue,
    auroraEnd = AuroraIndigo,
    surfaceRaised = ObsidianSurfaceRaised,
    hairlineBorder = ObsidianOutline,
    success = Emerald500,
    onSuccess = EmeraldInk,
    warning = Amber500,
    onWarning = AmberInk,
    incognitoBase = IncognitoBase,
    incognitoSurface = IncognitoSurface,
    incognitoAccent = AuroraIndigo,
    isAmoled = false,
)

val AmoledSwifraExtendedColors = DarkSwifraExtendedColors.copy(
    surfaceRaised = ObsidianSurface,
    hairlineBorder = ObsidianSurfaceRaised,
    isAmoled = true,
)

val LightSwifraExtendedColors = SwifraExtendedColors(
    auroraStart = AuroraCyanDeep,
    auroraMid = AuroraBlueDeep,
    auroraEnd = AuroraIndigoDeep,
    surfaceRaised = Slate200,
    hairlineBorder = Slate300,
    success = Emerald600,
    onSuccess = PureWhite,
    warning = Amber600,
    onWarning = PureWhite,
    incognitoBase = IncognitoBase,
    incognitoSurface = IncognitoSurface,
    incognitoAccent = AuroraIndigo,
    isAmoled = false,
)

val LocalSwifraColors = staticCompositionLocalOf { DarkSwifraExtendedColors }
