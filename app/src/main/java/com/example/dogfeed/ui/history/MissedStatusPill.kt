package com.example.dogfeed.ui.history

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.example.dogfeed.ui.components.StatusPill
import com.example.dogfeed.ui.theme.FeedStatus

/**
 * Status pill for a history row. Fed / Skipped / Late reuse the shared
 * [StatusPill]; Missed has no shared variant yet (T2.4 proved MISSED at the
 * data layer only), so [MissedStatusPill] is composed here inside the History
 * package — the Phase 3 integration pass reconciles it into the shared
 * component when it lands.
 */
@Composable
fun HistoryStatusPill(status: HistoryRowStatus, modifier: Modifier = Modifier) {
    when (status) {
        HistoryRowStatus.FED -> StatusPill(FeedStatus.FED, modifier)
        HistoryRowStatus.SKIPPED -> StatusPill(FeedStatus.SKIPPED, modifier)
        HistoryRowStatus.LATE -> StatusPill(FeedStatus.LATE, modifier)
        HistoryRowStatus.MISSED -> MissedStatusPill(modifier)
    }
}

/**
 * Missed-feeding pill, visually identical to the shared [StatusPill]
 * (fully-rounded tinted container, glyph, label) but on the error palette:
 * errorContainer fill with an error-colored "✕" and "Missed" label.
 */
@Composable
fun MissedStatusPill(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(percent = 50),
        color = scheme.errorContainer,
        contentColor = scheme.error,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MissedGlyph(Modifier.size(14.dp))
            Text(text = "Missed", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun MissedGlyph(modifier: Modifier) {
    val color = MaterialTheme.colorScheme.error
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.14f
        drawLine(
            color = color,
            start = Offset(w * 0.18f, h * 0.18f),
            end = Offset(w * 0.82f, h * 0.82f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.82f, h * 0.18f),
            end = Offset(w * 0.18f, h * 0.82f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}
