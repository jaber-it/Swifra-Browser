package com.swifra.browser.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * 60/120fps Motion & Spring Physics tokens for Swifra Browser.
 *
 * Performance contract:
 * Animate GPU-composited properties only via `Modifier.graphicsLayer { scaleX, scaleY,
 * translationX, translationY, alpha }` to avoid per-frame layout/recomposition thrashing.
 */
object SwifraMotion {

    // Duration Scale (ms)
    const val DurationInstant = 80
    const val DurationFast = 150
    const val DurationStandard = 220
    const val DurationEmphasized = 300
    const val DurationComplex = 450

    // Tactile press scale target
    const val PressScale = 0.96f

    // Intent-matched Easing Curves
    val EaseEnter: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val EaseExit: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    val EaseStandard: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    // Spring Physics Specs (tuned for 60Hz & 120Hz displays)
    fun <T> pressSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.75f,
        stiffness = 500f,
    )

    fun <T> snappySpring(): SpringSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 420f,
    )

    fun <T> standardSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = 320f,
    )

    fun <T> expressiveSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = 280f,
    )

    // Tween Helpers
    fun <T> enterTween(durationMillis: Int = DurationStandard): TweenSpec<T> = tween(
        durationMillis = durationMillis,
        easing = EaseEnter,
    )

    fun <T> exitTween(durationMillis: Int = DurationFast): TweenSpec<T> = tween(
        durationMillis = durationMillis,
        easing = EaseExit,
    )

    fun <T> reducedMotionTween(): TweenSpec<T> = tween(
        durationMillis = 120,
        easing = EaseStandard,
    )
}

/**
 * CompositionLocal indicating whether the user has disabled or reduced system animations.
 * When true, drop large translations/overshoot and use crisp opacity crossfades.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberSystemReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        } catch (_: Exception) {
            1f
        }
        scale == 0f
    }
}
