package com.dayone.app.ui.theme

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize

/**
 * Shared fast, tactile, non-bouncy motion specifications for DayOne.
 */
object DayOneMotion {
    const val DURATION_PRESS_MS = 140
    const val DURATION_FAST_MS = 160
    const val DURATION_MEDIUM_MS = 180
    const val DURATION_CONTENT_MS = 200
    const val DURATION_EXIT_MS = 140
    const val DURATION_ROUTE_ENTER_MS = 130
    const val DURATION_ROUTE_EXIT_MS = 100

    val Easing: Easing = FastOutSlowInEasing

    fun <T> pressTween(): TweenSpec<T> = tween(durationMillis = DURATION_PRESS_MS, easing = Easing)

    fun <T> fastTween(): TweenSpec<T> = tween(durationMillis = DURATION_FAST_MS, easing = Easing)

    fun <T> mediumTween(): TweenSpec<T> = tween(durationMillis = DURATION_MEDIUM_MS, easing = Easing)

    fun <T> exitTween(): TweenSpec<T> = tween(durationMillis = DURATION_EXIT_MS, easing = Easing)

    fun <T> routeEnterTween(): TweenSpec<T> = tween(durationMillis = DURATION_ROUTE_ENTER_MS, easing = Easing)

    fun <T> routeExitTween(): TweenSpec<T> = tween(durationMillis = DURATION_ROUTE_EXIT_MS, easing = Easing)

    fun contentSizeSpec(): FiniteAnimationSpec<IntSize> = tween(durationMillis = DURATION_CONTENT_MS, easing = Easing)
}

fun Modifier.dayOneAnimateContentSize(): Modifier =
    animateContentSize(animationSpec = DayOneMotion.contentSizeSpec())
