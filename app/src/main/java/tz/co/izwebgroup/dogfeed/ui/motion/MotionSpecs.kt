package tz.co.izwebgroup.dogfeed.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * The app's motion language: one set of timings so a row entrance, a dialog
 * and a screen push all feel like the same product. All animation specs are
 * finite — nothing here repeats forever, which keeps Compose UI-test idling
 * healthy (see AGENTS.md, "Motion system").
 */
object DogFeedMotionSpecs {
    const val ENTER_DURATION_MS = 320
    const val EXIT_DURATION_MS = 200
    const val STAGGER_STEP_MS = 45
    const val COUNT_UP_DURATION_MS = 750

    /** Snappy, slightly springy entrance for sheets, dialogs and rows. */
    val entranceSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.9f,
        stiffness = 620f,
    )

    /** Softer spring for larger surfaces (the schedule-editor screen push). */
    val screenSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.94f,
        stiffness = 380f,
    )

    /** Slide-transition springs: navigation types slide specs as IntOffset. */
    val slideSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.94f,
        stiffness = 380f,
    )

    val enterTween: FiniteAnimationSpec<Float> = tween(
        durationMillis = ENTER_DURATION_MS,
        easing = FastOutSlowInEasing,
    )

    val exitTween: FiniteAnimationSpec<Float> = tween(
        durationMillis = EXIT_DURATION_MS,
        easing = FastOutSlowInEasing,
    )
}

/**
 * Fade-and-rise entrance for a surface that is not part of a staggered list
 * (hero card, weekly summary card, sheet content). One finite run per
 * composition; instant when motion is reduced.
 */
@Composable
fun Modifier.dogFeedRiseEntrance(
    rise: Int = 20,
    delayMillis: Int = 0,
): Modifier {
    if (!LocalDogFeedMotion.current.animationsEnabled) return this
    val risePx = with(LocalDensity.current) { rise.dp.toPx() }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        progress.animateTo(1f, DogFeedMotionSpecs.entranceSpring)
    }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * risePx
    }
}

/**
 * Scale-and-fade entrance for dialog content: the M3 dialog window appears
 * with its system animation, and the content inside settles into place with
 * a small spring. Instant when motion is reduced.
 */
@Composable
fun Modifier.dogFeedDialogEntrance(): Modifier {
    if (!LocalDogFeedMotion.current.animationsEnabled) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, DogFeedMotionSpecs.entranceSpring)
    }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        val scale = 0.92f + 0.08f * p
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Content entrance for bottom sheets: M3 slides the sheet itself in; this
 * lifts its content slightly behind that motion so the sheet feels layered.
 * Instant when motion is reduced.
 */
@Composable
fun Modifier.dogFeedSheetEntrance(): Modifier {
    if (!LocalDogFeedMotion.current.animationsEnabled) return this
    val risePx = with(LocalDensity.current) { 16.dp.toPx() }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, DogFeedMotionSpecs.entranceSpring)
    }
    return this.graphicsLayer {
        val p = progress.value
        alpha = 0.4f + 0.6f * p
        translationY = (1f - p) * risePx
    }
}
