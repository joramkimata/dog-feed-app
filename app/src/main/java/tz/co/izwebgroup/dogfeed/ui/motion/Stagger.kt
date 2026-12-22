package tz.co.izwebgroup.dogfeed.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Tracks which list rows have already played their entrance so scrolling a
 * row back into composition does not replay it, while genuinely new rows
 * (a feeding just logged, a filter switch) still animate in.
 */
class RowEntranceTracker {
    private val seenKeys = mutableSetOf<String>()

    /** True the first time [key] is claimed; false afterwards. */
    fun claim(key: String): Boolean = seenKeys.add(key)
}

/**
 * Staggered list-row entrance: fade + short rise, each row starting
 * [DogFeedMotionSpecs.STAGGER_STEP_MS] after the previous one (capped so a
 * long list does not wait on its tail). One finite run per row key; rows
 * already seen — e.g. scrolled back into view — appear instantly.
 * Instant when motion is reduced.
 *
 * [index] is the row's position in the list and only feeds the stagger
 * delay; [key] must be stable per row (a log id, not a position).
 */
@Composable
fun Modifier.dogFeedRowEntrance(
    tracker: RowEntranceTracker,
    key: String,
    index: Int,
): Modifier {
    if (!LocalDogFeedMotion.current.animationsEnabled) return this
    val animate = remember(key) { tracker.claim(key) }
    if (!animate) return this
    val risePx = with(LocalDensity.current) { 18.dp.toPx() }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(key) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 380,
                delayMillis = (index % 10) * DogFeedMotionSpecs.STAGGER_STEP_MS,
                easing = FastOutSlowInEasing,
            ),
        )
    }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * risePx
    }
}
