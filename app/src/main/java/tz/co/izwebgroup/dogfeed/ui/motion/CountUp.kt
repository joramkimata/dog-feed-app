package tz.co.izwebgroup.dogfeed.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlin.math.roundToInt

/**
 * Counts a whole number up from zero when its screen first appears (and
 * eases to any later change, e.g. a streak that just extended). One finite
 * tween per target — no repeating animation, so Compose UI-test idling is
 * unaffected. Reduced motion shows the final number immediately.
 */
@Composable
fun rememberCountUp(target: Int): Int {
    if (!LocalDogFeedMotion.current.animationsEnabled) return target
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) {
        anim.animateTo(
            targetValue = target.toFloat(),
            animationSpec = tween(
                durationMillis = DogFeedMotionSpecs.COUNT_UP_DURATION_MS,
                delayMillis = 150,
                easing = FastOutSlowInEasing,
            ),
        )
    }
    // Only recompose the consumer when the *displayed integer* changes, not
    // on every animation frame.
    val shown by remember(anim) {
        derivedStateOf { anim.value.roundToInt() }
    }
    return shown
}
