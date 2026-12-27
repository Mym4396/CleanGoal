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

    /** Shared-axis X push transition when entering a detail or secondary screen. */
    fun detailPushEnter(): EnterTransition =
        slideInHorizontally(
            animationSpec = tween<IntOffset>(durationMillis = 300, easing = EmphasizedDecelerate),
            initialOffsetX = { fullWidth -> (fullWidth * 0.16f).toInt() },
        ) + fadeIn(
            animationSpec = effectsEnter(durationMillis = 240),
        )

    fun detailPushExit(): ExitTransition =
        slideOutHorizontally(
            animationSpec = tween<IntOffset>(durationMillis = 260, easing = EmphasizedDecelerate),
            targetOffsetX = { fullWidth -> -(fullWidth * 0.06f).toInt() },
        ) + scaleOut(
            targetScale = 0.965f,
            animationSpec = effectsEnter(durationMillis = 260),
        ) + fadeOut(
            animationSpec = effectsExit(durationMillis = 200),
        )

    /** Inverse shared-axis X pop transition when navigating back from a detail screen. */
    fun detailPopEnter(): EnterTransition =
        slideInHorizontally(
            animationSpec = tween<IntOffset>(durationMillis = 280, easing = EmphasizedDecelerate),
            initialOffsetX = { fullWidth -> -(fullWidth * 0.06f).toInt() },
        ) + scaleIn(
            initialScale = 0.965f,
            animationSpec = effectsEnter(durationMillis = 280),
        ) + fadeIn(
            animationSpec = effectsEnter(durationMillis = 220),
        )

    fun detailPopExit(): ExitTransition =
        slideOutHorizontally(
            animationSpec = tween<IntOffset>(durationMillis = 220, easing = EmphasizedAccelerate),
            targetOffsetX = { fullWidth -> (fullWidth * 0.18f).toInt() },
        ) + fadeOut(
            animationSpec = effectsExit(durationMillis = 180),
        )
}
