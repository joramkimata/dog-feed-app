package tz.co.izwebgroup.dogfeed.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import tz.co.izwebgroup.dogfeed.domain.model.TimelineStatus
import tz.co.izwebgroup.dogfeed.ui.components.StatusPill
import tz.co.izwebgroup.dogfeed.ui.theme.FeedStatus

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
