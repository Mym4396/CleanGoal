package com.cleangoal.app.core.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset

/**
 * Unified Material 3 emphasized easing curves, tactile spring specs, and navigation transition
 * builders so every screen, dock, and micro-interaction shares one physical language.
 */
object CleanGoalMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    val SpatialFastFloat: SpringSpec<Float> = spring(
        dampingRatio = 0.84f,
        stiffness = 520f,
    )

    val SpatialDefaultFloat: SpringSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 380f,
    )

    val SpatialPressFloat: SpringSpec<Float> = spring(
        dampingRatio = 0.74f,
        stiffness = 620f,
    )

    val SpatialIconPopFloat: SpringSpec<Float> = spring(
        dampingRatio = 0.70f,
        stiffness = 500f,
    )

    fun <T> effectsEnter(durationMillis: Int = 220): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedDecelerate)

    fun <T> effectsExit(durationMillis: Int = 160): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedAccelerate)

    /**
     * Top-level tab ↔ tab glide: subtle directional horizontal offset with gentle settle scale.
     * [direction] >= 0 slides from right to left (advancing tab index); < 0 reverses.
     */
    fun topLevelTabEnter(direction: Int): EnterTransition {
        val sign = if (direction >= 0) 1 else -1
        return slideInHorizontally(
            animationSpec = tween<IntOffset>(durationMillis = 240, easing = EmphasizedDecelerate),
            initialOffsetX = { fullWidth -> (fullWidth * 0.045f * sign).toInt() },
        ) + scaleIn(
            initialScale = 0.985f,
            animationSpec = effectsEnter(durationMillis = 240),
        ) + fadeIn(
            animationSpec = effectsEnter(durationMillis = 200),
        )
    }

    fun topLevelTabExit(direction: Int): ExitTransition {
        val sign = if (direction >= 0) -1 else 1
        return slideOutHorizontally(
            animationSpec = tween<IntOffset>(durationMillis = 180, easing = EmphasizedAccelerate),
            targetOffsetX = { fullWidth -> (fullWidth * 0.045f * sign).toInt() },
        ) + scaleOut(
            targetScale = 0.985f,
            animationSpec = effectsExit(durationMillis = 150),
        ) + fadeOut(
            animationSpec = effectsExit(durationMillis = 150),
        )
    }

    /**
     * Coupled detail push/pop uses one shared spec and exact full-width tiling: the incoming and
     * outgoing rects touch edge-to-edge at every frame for ANY curve, leaving neither a background
     * gap nor draw-order overlap. Push and pop are literal time-reversals (mirrored offsets, same
     * duration and easing) so entering and leaving a detail feel like the exact same motion reversed,
     * and predictive-back gesture seeking scrubs both sides in lockstep.
     */
    private val detailSlideSpec = tween<IntOffset>(
        durationMillis = 280,
        easing = EmphasizedDecelerate,
    )

    /** Push enter: new detail page slides in from the right edge (+W -> 0). */
    fun detailPushEnter(): EnterTransition =
        slideInHorizontally(
            animationSpec = detailSlideSpec,
            initialOffsetX = { fullWidth -> fullWidth },
        )

    /** Push exit: outgoing screen recedes to the left edge (0 -> -W), touching the incoming page. */
    fun detailPushExit(): ExitTransition =
        slideOutHorizontally(
            animationSpec = detailSlideSpec,
            targetOffsetX = { fullWidth -> -fullWidth },
        )

    /** Pop enter (mirror of [detailPushExit]): returning screen slides back from left (-W -> 0). */
    fun detailPopEnter(): EnterTransition =
        slideInHorizontally(
            animationSpec = detailSlideSpec,
            initialOffsetX = { fullWidth -> -fullWidth },
        )

    /** Pop exit (mirror of [detailPushEnter]): detail slides out to the right (0 -> +W). */
    fun detailPopExit(): ExitTransition =
        slideOutHorizontally(
            animationSpec = detailSlideSpec,
            targetOffsetX = { fullWidth -> fullWidth },
        )
}
