package ir.gashtino.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import ir.gashtino.app.core.persian.Persian
import kotlin.math.abs

/**
 * Central motion kit (juice pass). Every animation funnels through here so the
 * «کاهش انیمیشن» accessibility toggle (R01/accessibility) can neutralize motion
 * app-wide in one place. Springs are deliberately springy-but-short: overshoot on
 * stamps and buttons, no long loops.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

object Motion {
    /** Snappy scale for press feedback. */
    val pressSpring = spring<Float>(dampingRatio = 0.5f, stiffness = 900f)
}

/**
 * Press-dip for Material buttons: dip to 0.96 while pressed, spring back.
 * Pass the Button's `interactionSource` through [interactionSource] so the
 * pressed state and the scale share one source. Reduced motion pins it at 1.
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
): Modifier = composed {
    val reduced = LocalReducedMotion.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduced) 0.96f else 1f,
        animationSpec = if (reduced) snap() else Motion.pressSpring,
        label = "press",
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/**
 * Press-bounce + click: scale dips while pressed and springs back.
 * Drop-in replacement for `clickable` on custom (non-Material) surfaces.
 */
fun Modifier.bounceClick(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val reduced = LocalReducedMotion.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduced) 0.965f else 1f,
        animationSpec = if (reduced) snap() else Motion.pressSpring,
        label = "press",
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(
            interactionSource = source,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = onClick,
        )
}

/** Count-up on first appearance and animated transitions on change (Persian digits). */
@Composable
fun animatedPersianInt(value: Int): String {
    val reduced = LocalReducedMotion.current
    var target by remember { mutableStateOf(if (reduced) value else 0) }
    LaunchedEffect(value) { target = value }
    val shown by animateFloatAsState(
        targetValue = target.toFloat(),
        animationSpec = if (reduced) snap() else tween(650, easing = androidx.compose.animation.core.EaseOutCubic),
        label = "count",
    )
    return Persian.toPersianDigits((if (reduced) value else shown).toInt().toLong())
}

/**
 * Stamp entrance: comes down "pressed into paper" — oversized, tilted, transparent →
 * settles with overshoot. Used on S15 approval and new stamps. Re-run by changing [key].
 */
@Composable
fun Modifier.stampEntrance(key: Any? = Unit): Modifier {
    val reduced = LocalReducedMotion.current
    val progress = remember(key) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(key, reduced) {
        // Toggle flipped mid-flight must snap to rest, not freeze mid-spring.
        if (reduced) progress.snapTo(1f)
        else progress.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f))
    }
    return graphicsLayer {
        val t = progress.value
        alpha = if (t < 0.15f) t / 0.15f else 1f
        // 2.4 → 1.0 with spring overshoot settling into place.
        val s = 2.4f + (1f - 2.4f) * t
        scaleX = s; scaleY = s
        rotationZ = -9f * (1f - t)
    }
}

/** Staggered rise-in for section/list content: fade + slide up ~42px. */
@Composable
fun Modifier.riseIn(index: Int = 0, baseDelayMs: Int = 40): Modifier {
    val reduced = LocalReducedMotion.current
    val vis = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reduced) {
        // Mid-flight toggle must snap visible too, never leave content frozen faded.
        if (reduced) vis.snapTo(1f)
        else {
            if (baseDelayMs + index * 55 > 0) kotlinx.coroutines.delay(baseDelayMs + index * 55L)
            vis.animateTo(1f, tween(260, easing = androidx.compose.animation.core.EaseOutCubic))
        }
    }
    return graphicsLayer {
        alpha = vis.value
        translationY = (1f - vis.value) * 42f
    }
}

/** Small tactile confirmation on meaningful wins (stamp earned, submit). */
@Composable
fun rememberWinHaptic(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    val reduced = LocalReducedMotion.current
    return {
        if (!reduced) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

/** Page-parallax scale factor for pagers (onboarding). */
@Composable
fun parallaxScale(offset: Float): Float =
    if (LocalReducedMotion.current) 1f else 1f - abs(offset) * 0.07f
