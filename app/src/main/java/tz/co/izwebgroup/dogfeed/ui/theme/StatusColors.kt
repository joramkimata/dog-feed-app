package tz.co.izwebgroup.dogfeed.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Feeding log states used across timeline rows, history and notifications. */
enum class FeedStatus { FED, SKIPPED, LATE, UPCOMING, MISSED }

/** Container/content pair for one status, mirroring the mockup pill styling. */
data class StatusColors(val container: Color, val content: Color)

/**
 * Status palette kept outside [androidx.compose.material3.ColorScheme] because M3
 * has no success/warn slots. Provided by [DogFeedTheme] via
 * [LocalDogFeedStatusColors]; the default is the light palette so previews and
 * tests work without a parent theme.
 */
data class DogFeedStatusPalette(
    val fed: StatusColors,
    val skipped: StatusColors,
    val late: StatusColors,
    val upcoming: StatusColors,
    val missed: StatusColors,
) {
    fun forStatus(status: FeedStatus): StatusColors = when (status) {
        FeedStatus.FED -> fed
        FeedStatus.SKIPPED -> skipped
        FeedStatus.LATE -> late
        FeedStatus.UPCOMING -> upcoming
        FeedStatus.MISSED -> missed
    }
}

val LightStatusPalette = DogFeedStatusPalette(
    fed = StatusColors(StatusFedContainerLight, StatusFedLight),
    // Mockups reuse the amber pair for Skipped and Late; Missed (added after
    // the mockups, in T2.4) joins the same warn family.
    skipped = StatusColors(StatusSkippedContainerLight, StatusSkippedLight),
    late = StatusColors(StatusSkippedContainerLight, StatusSkippedLight),
    upcoming = StatusColors(StatusUpcomingContainerLight, StatusUpcomingLight),
    missed = StatusColors(StatusSkippedContainerLight, StatusSkippedLight),
)

val DarkStatusPalette = DogFeedStatusPalette(
    fed = StatusColors(StatusFedContainerDark, StatusFedDark),
    skipped = StatusColors(StatusSkippedContainerDark, StatusSkippedDark),
    late = StatusColors(StatusSkippedContainerDark, StatusSkippedDark),
    upcoming = StatusColors(StatusUpcomingContainerDark, StatusUpcomingDark),
    missed = StatusColors(StatusSkippedContainerDark, StatusSkippedDark),
)

val LocalDogFeedStatusColors = staticCompositionLocalOf { LightStatusPalette }
