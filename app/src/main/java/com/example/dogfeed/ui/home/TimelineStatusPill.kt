package com.example.dogfeed.ui.home

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.example.dogfeed.domain.model.TimelineStatus
import com.example.dogfeed.ui.components.StatusPill
import com.example.dogfeed.ui.theme.FeedStatus
import com.example.dogfeed.ui.theme.LocalDogFeedStatusColors

/**
 * Status pill for a timeline row. The shared [StatusPill] covers the four
 * [FeedStatus] values; MISSED only exists on [TimelineStatus] (the T2.4
 * worker's output), so it renders through the local [MissedPill] here instead
 * of touching the shared component. A later phase can fold MISSED into the
 * shared palette and delete this file.
 */
@Composable
fun TimelineStatusPill(status: TimelineStatus, modifier: Modifier = Modifier) {
    when (status) {
        TimelineStatus.FED -> StatusPill(FeedStatus.FED, modifier)
        TimelineStatus.SKIPPED -> StatusPill(FeedStatus.SKIPPED, modifier)
        TimelineStatus.LATE -> StatusPill(FeedStatus.LATE, modifier)
        TimelineStatus.UPCOMING -> StatusPill(FeedStatus.UPCOMING, modifier)
        TimelineStatus.MISSED -> MissedPill(modifier)
    }
}

/** Mirrors [StatusPill]'s look; reuses the amber Skipped pair (missed = warned). */
@Composable
private fun MissedPill(modifier: Modifier = Modifier) {
    val colors = LocalDogFeedStatusColors.current.skipped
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
            Canvas(modifier = Modifier.size(14.dp)) {
                val w = size.width
                val h = size.height
                val strokeWidth = w * 0.14f
                drawLine(
                    color = colors.content,
                    start = Offset(w * 0.5f, h * 0.1f),
                    end = Offset(w * 0.5f, h * 0.62f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                drawCircle(color = colors.content, radius = w * 0.09f, center = Offset(w * 0.5f, h * 0.88f))
            }
            Text(
                text = "Missed",
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
