package tz.co.izwebgroup.dogfeed.domain.model

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import java.time.LocalDateTime

/**
 * The next scheduled feeding, resolved for the Home hero card (mockup 01):
 * the winning schedule, its pet (null only if the pet row vanished under us),
 * and the exact upcoming occurrence — the DAO query selects the schedule but
 * not which day it lands on, so [ObserveNextFeed] derives [nextAt] with the
 * same day-of-week rule.
 */
data class NextFeed(
    val schedule: FeedingSchedule,
    val pet: Pet?,
    val nextAt: LocalDateTime,
)
