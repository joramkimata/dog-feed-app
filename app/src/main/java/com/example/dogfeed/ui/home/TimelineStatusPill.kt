package com.example.dogfeed.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.dogfeed.domain.model.TimelineStatus
import com.example.dogfeed.ui.components.StatusPill
import com.example.dogfeed.ui.theme.FeedStatus

/**
 * Status pill for a timeline row: maps the domain [TimelineStatus]
 * (including MISSED from the T2.4 reconcile worker) onto the shared
 * [StatusPill].
 */
@Composable
fun TimelineStatusPill(status: TimelineStatus, modifier: Modifier = Modifier) {
    StatusPill(status.toFeedStatus(), modifier)
}

private fun TimelineStatus.toFeedStatus(): FeedStatus = when (this) {
    TimelineStatus.FED -> FeedStatus.FED
    TimelineStatus.SKIPPED -> FeedStatus.SKIPPED
    TimelineStatus.LATE -> FeedStatus.LATE
    TimelineStatus.UPCOMING -> FeedStatus.UPCOMING
    TimelineStatus.MISSED -> FeedStatus.MISSED
}
