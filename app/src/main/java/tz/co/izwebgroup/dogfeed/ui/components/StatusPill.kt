package tz.co.izwebgroup.dogfeed.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.dp
import tz.co.izwebgroup.dogfeed.ui.theme.FeedStatus
import tz.co.izwebgroup.dogfeed.ui.theme.LocalDogFeedStatusColors

fun FeedStatus.label(): String = when (this) {
    FeedStatus.FED -> "Fed"
    FeedStatus.SKIPPED -> "Skipped"
    FeedStatus.LATE -> "Late"
    FeedStatus.UPCOMING -> "Upcoming"
    FeedStatus.MISSED -> "Missed"
}

/**
 * Fed / Skipped / Late / Upcoming pill from the mockups: tinted container,
 * status glyph, label. Colors come from [LocalDogFeedStatusColors].
 */
@Composable
fun StatusPill(
    status: FeedStatus,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDogFeedStatusColors.current.forStatus(status)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(percent = 50),
        color = colors.container,
        contentColor = colors.content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StatusGlyph(status, Modifier.size(14.dp))
            Text(
                text = status.label(),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun StatusGlyph(status: FeedStatus, modifier: Modifier) {
    val color = LocalDogFeedStatusColors.current.forStatus(status).content
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.14f
        when (status) {
            FeedStatus.FED -> {
                // checkmark
                drawLine(
                    color = color,
                    start = Offset(w * 0.12f, h * 0.55f),
                    end = Offset(w * 0.4f, h * 0.82f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = color,
                    start = Offset(w * 0.4f, h * 0.82f),
                    end = Offset(w * 0.9f, h * 0.2f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
            FeedStatus.SKIPPED, FeedStatus.LATE, FeedStatus.MISSED -> {
                // exclamation mark
                drawLine(
                    color = color,
                    start = Offset(w * 0.5f, h * 0.1f),
                    end = Offset(w * 0.5f, h * 0.62f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                drawCircle(color = color, radius = w * 0.09f, center = Offset(w * 0.5f, h * 0.88f))
            }
            FeedStatus.UPCOMING -> {
                drawCircle(color = color, radius = w * 0.28f, center = Offset(w * 0.5f, h * 0.5f))
            }
        }
    }
}
