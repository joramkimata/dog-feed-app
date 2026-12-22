package tz.co.izwebgroup.dogfeed.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/** How many gentle pulses the hero ring plays while feeding time is near.
 * Finite on purpose: repeating animations stall Compose UI-test idling. */
private const val RING_PULSE_COUNT = 3
private const val RING_PULSE_HALF_MS = 420

/**
 * Hero-ring sweep: the arc starts empty when the screen appears and sweeps
 * to [targetProgress], then eases to any later change (the 15s countdown
 * tick nudges it a little). Instant under reduced motion.
 */
@Composable
fun rememberRingSweep(targetProgress: Float): Float {
    if (!LocalDogFeedMotion.current.animationsEnabled) return targetProgress
    val anim = remember { Animatable(0f) }
    LaunchedEffect(targetProgress) {
        anim.animateTo(
            targetValue = targetProgress.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        )
    }
    return anim.value
}

/**
 * Gentle scale pulse for the hero ring while the feeding is due or nearly
 * due. Plays [RING_PULSE_COUNT] finite pulses (~2.5s total) and then rests;
 * recomposes pulse again whenever [active] turns true. No-ops under reduced
 * motion or when [active] is false.
 */
@Composable
fun Modifier.dogFeedRingPulse(active: Boolean): Modifier {
    if (!LocalDogFeedMotion.current.animationsEnabled || !active) return this
    val scale = remember { Animatable(1f) }
    LaunchedEffect(active) {
        repeat(RING_PULSE_COUNT) {
            scale.animateTo(1.05f, tween(durationMillis = RING_PULSE_HALF_MS, easing = FastOutSlowInEasing))
            scale.animateTo(1f, tween(durationMillis = RING_PULSE_HALF_MS, easing = FastOutSlowInEasing))
        }
    }
    return this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
