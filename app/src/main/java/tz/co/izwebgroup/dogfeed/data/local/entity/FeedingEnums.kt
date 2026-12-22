package tz.co.izwebgroup.dogfeed.data.local.entity

/**
 * Stored feeding-log statuses.
 *
 * Covers the mockup pills (Fed / Skipped / Late) plus Missed, written by the
 * T2.4 reconcile worker for past-due schedules that were never logged.
 * "Upcoming" is a derived display state for logs whose planned time has not
 * arrived yet (see `ui/theme` FeedStatus) and is deliberately NOT stored.
 */
enum class FeedingStatus {
    FED,
    SKIPPED,
    LATE,
    MISSED,
}

/** Food kinds offered as chips in the schedule editor mockup (02_new_feeding). */
enum class FoodType {
    DRY,
    WET,
    RAW,
    TREATS,
}
