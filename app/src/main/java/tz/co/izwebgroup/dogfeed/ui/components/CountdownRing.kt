package tz.co.izwebgroup.dogfeed.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Arc-progress ring from the home screen hero card. [progress] is 0..1 of
 * the full circle, drawn clockwise from 12 o'clock. Center [content] (a paw
 * by default) is overlaid in the middle.
 *
 * Default colors suit a plain surface; the home hero card passes its own
 * pair from LocalDogFeedHeroColors so the ring reads on a tinted card.
 */
@Composable
fun CountdownRing(
    progress: Float,
    modifier: Modifier = Modifier,
    trackColor: Color = MaterialTheme.colorScheme.outlineVariant,
    progressColor: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = 5.dp,
    // The ring is a progress graphic, not decoration: pass a label like
    // "Feeding in 3 hours 20 minutes" so TalkBack can announce it.
    contentDescription: String? = null,
    content: @Composable () -> Unit = {
        PawIcon(modifier = Modifier.size(26.dp), contentDescription = null)
    },
) {
    Box(
        modifier = modifier.semantics {
            if (contentDescription != null) this.contentDescription = contentDescription
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = strokeWidth.toPx()
            val topLeft = Offset(stroke / 2, stroke / 2)
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawCircle(
                color = trackColor,
                radius = minOf(size.width, size.height) / 2f - stroke / 2f,
                center = Offset(size.width / 2f, size.height / 2f),
                style = Stroke(width = stroke),
            )
            drawArc(
                color = progressColor,
                topLeft = topLeft,
                size = arcSize,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) { content() }
    }
}
