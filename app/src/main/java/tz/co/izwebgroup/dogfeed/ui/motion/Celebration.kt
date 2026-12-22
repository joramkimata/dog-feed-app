package tz.co.izwebgroup.dogfeed.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * The feed-logged celebration: a ~1s burst of brand-coloured paw prints,
 * dots and confetti squares from the centre of the screen. Tasteful by
 * design — small particles, one fade-in and one fade-out, no looping.
 *
 * [CelebrationBurstState.trigger] may be called any number of times; each
 * call replays the burst once. When motion is reduced, [trigger] is a no-op
 * and the overlay never draws.
 */
class CelebrationBurstState {
    internal var runId by mutableIntStateOf(0)
        private set

    /** Play the burst once (no-op when motion is reduced). */
    fun trigger() {
        runId += 1
    }
}

@Composable
fun rememberCelebrationBurst(): CelebrationBurstState = remember { CelebrationBurstState() }

private const val BURST_DURATION_MS = 1000
private const val PARTICLE_COUNT = 14

/**
 * Draw the burst overlay. Place it as the last child of a Box covering the
 * area that should celebrate; it never intercepts touches.
 */
@Composable
fun CelebrationBurst(state: CelebrationBurstState, modifier: Modifier = Modifier) {
    if (!LocalDogFeedMotion.current.animationsEnabled) return
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.tertiary,
    )
    val progress = remember { Animatable(1f) }
    val runId = state.runId
    LaunchedEffect(runId) {
        if (runId == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = BURST_DURATION_MS, easing = FastOutSlowInEasing))
    }
    val t = progress.value
    if (t <= 0f || t >= 1f) return
    Canvas(modifier) {
        drawBurst(t = t, colors = colors)
    }
}

/**
 * Deterministic particle field: golden-angle spread so the burst looks
 * organic without any randomness (same burst every time, snapshot-stable).
 */
private fun DrawScope.drawBurst(t: Float, colors: List<Color>) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxRadius = minOf(size.width, size.height) * 0.36f
    val travel = 1f - (1f - t).pow(3) // cubic ease-out
    val fadeIn = (t / 0.12f).coerceIn(0f, 1f)
    val fadeOut = ((1f - t) / 0.35f).coerceIn(0f, 1f)
    val masterAlpha = fadeIn * fadeOut
    // Gentle settle: particles drift a touch downward as they slow.
    val droop = t * t * size.height * 0.03f

    for (i in 0 until PARTICLE_COUNT) {
        val angle = (i * 137.508f + 24f) * (PI / 180).toFloat()
        val ring = 0.55f + 0.45f * ((i * 37) % 10) / 10f
        val distance = maxRadius * ring * travel
        val pos = Offset(
            x = center.x + cos(angle) * distance,
            y = center.y + sin(angle) * distance + droop,
        )
        val particleAlpha =
            masterAlpha * (0.7f + 0.3f * ((i * 53) % 7) / 7f)
        if (particleAlpha <= 0.01f) continue
        val popIn = (t / 0.22f).coerceIn(0f, 1f)
        val base = (9f + (i * 29) % 8) * density
        val particleSize = base * (0.5f + 0.5f * popIn)
        val color = colors[i % colors.size]
        when (i % 3) {
            0 -> drawPaw(pos, particleSize, angleDegrees = i * 47f, color, particleAlpha)
            1 -> drawCircle(
                color = color,
                alpha = particleAlpha,
                radius = particleSize * 0.35f,
                center = pos,
            )
            else -> rotate(degrees = i * 63f + t * 140f, pivot = pos) {
                drawRect(
                    color = color,
                    alpha = particleAlpha,
                    topLeft = Offset(pos.x - particleSize * 0.3f, pos.y - particleSize * 0.3f),
                    size = Size(particleSize * 0.6f, particleSize * 0.6f),
                )
            }
        }
    }
}

/** A stylised paw: one pad plus four toes in an arc, rotated to face outward. */
private fun DrawScope.drawPaw(
    center: Offset,
    sizePx: Float,
    angleDegrees: Float,
    color: Color,
    alpha: Float,
) {
    rotate(degrees = angleDegrees, pivot = center) {
        val s = sizePx
        // Main pad.
        drawOval(
            color = color,
            alpha = alpha,
            topLeft = Offset(center.x - s * 0.30f, center.y - s * 0.02f),
            size = Size(s * 0.60f, s * 0.46f),
        )
        // Four toes fanned above the pad.
        val toeWidth = s * 0.20f
        val toeHeight = s * 0.28f
        for (deg in listOf(-54f, -18f, 18f, 54f)) {
            val rad = (deg * (PI / 180)).toFloat()
            val toeCenter = Offset(
                x = center.x + sin(rad) * s * 0.40f,
                y = center.y - s * 0.16f - cos(rad) * s * 0.26f,
            )
            drawOval(
                color = color,
                alpha = alpha,
                topLeft = Offset(toeCenter.x - toeWidth / 2f, toeCenter.y - toeHeight / 2f),
                size = Size(toeWidth, toeHeight),
            )
        }
    }
}
