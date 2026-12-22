package tz.co.izwebgroup.dogfeed.domain.usecase

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.ReminderScheduler
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

/**
 * Records a feeding outcome. Two modes:
 * - quick-log an existing timeline row ([LogFeedRequest.logId]): updates its
 *   status and actual time in place;
 * - write a new log: tied to a schedule ([LogFeedRequest.scheduleId], whose
 *   pet and time-of-day win) or ad-hoc (pet + [LogFeedRequest.at] as planned).
 *
 * The reminder-alarm side plugs into [ReminderScheduler.onFeedLogged], which
 * cancels the consumed occurrence's alarm and arms the next one (T2.2+).
 */
class LogFeed @Inject constructor(
    private val logRepository: LogRepository,
    private val scheduleRepository: ScheduleRepository,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend operator fun invoke(request: LogFeedRequest): Long {
        val atMillis = request.at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val logId = request.logId
        if (logId != null) {
            logRepository.markLogged(logId, request.status, actualAtFor(request.status, atMillis))
            return logId
        }

        val schedule = request.scheduleId?.let { scheduleRepository.getSchedule(it) }
        val plannedAt = if (schedule != null) {
            request.at.toLocalDate().atTime(schedule.timeOfDay)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } else {
            atMillis
        }
        // The T2.4 reconcile pass may already have written a MISSED row for
        // this occurrence; logging the feeding late converts that row instead
        // of leaving a duplicate MISSED + FED pair on the same slot.
        if (schedule != null) {
            val existing = logRepository.getLogForOccurrence(schedule.id, plannedAt)
            if (existing != null && existing.status == FeedingStatus.MISSED) {
                logRepository.markLogged(
                    existing.id,
                    request.status,
                    actualAtFor(request.status, atMillis),
                )
                reminderScheduler.onFeedLogged(schedule.id)
                return existing.id
            }
        }
        val insertedId = logRepository.insertLog(
            FeedingLog(
                scheduleId = schedule?.id,
                petId = schedule?.petId ?: request.petId,
                plannedAt = plannedAt,
                actualAt = actualAtFor(request.status, atMillis),
                status = request.status,
                note = request.note,
            )
        )
        reminderScheduler.onFeedLogged(schedule?.id)
        return insertedId
    }

    /** Only FED and LATE actually happened at a time; SKIPPED/MISSED have none. */
    private fun actualAtFor(status: FeedingStatus, atMillis: Long): Long? =
        if (status == FeedingStatus.FED || status == FeedingStatus.LATE) atMillis else null
}

data class LogFeedRequest(
    /** Quick-log mode: update this existing log instead of inserting. */
    val logId: Long? = null,
    /** New-log mode tied to a schedule; schedule's pet and time-of-day win. */
    val scheduleId: Long? = null,
    /** Required for ad-hoc meals (FAB bottom sheet, mockup 01). */
    val petId: Long,
    val status: FeedingStatus,
    val note: String? = null,
    val at: LocalDateTime = LocalDateTime.now(),
)
