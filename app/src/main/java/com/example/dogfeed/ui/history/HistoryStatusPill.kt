package com.example.dogfeed.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.dogfeed.ui.components.StatusPill
import com.example.dogfeed.ui.theme.FeedStatus

/**
 * Status pill for a history row: maps [HistoryRowStatus] (including MISSED,
 * the T2.4 reconcile worker's verdict) onto the shared [StatusPill].
 */
@Composable
fun HistoryStatusPill(status: HistoryRowStatus, modifier: Modifier = Modifier) {
    StatusPill(status.toFeedStatus(), modifier)
}

private fun HistoryRowStatus.toFeedStatus(): FeedStatus = when (this) {
    HistoryRowStatus.FED -> FeedStatus.FED
    HistoryRowStatus.SKIPPED -> FeedStatus.SKIPPED
    HistoryRowStatus.LATE -> FeedStatus.LATE
    HistoryRowStatus.MISSED -> FeedStatus.MISSED
}
