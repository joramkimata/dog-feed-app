package tz.co.izwebgroup.dogfeed.domain.usecase

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.NextTriggerCalculator
import tz.co.izwebgroup.dogfeed.domain.QuietHoursStore
import tz.co.izwebgroup.dogfeed.domain.ReminderScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

/**
 * Marks unlogged past-due occurrences as [FeedingStatus.MISSED] and re-arms
 * every enabled schedule's alarm (T2.4). Schedules inside [QuietHours] are
 * skipped entirely — no reminder, no MISSED mark (T3.5).
 *
 * Past-due is decided from wall-clock occurrence times recomputed the same
 * DST-safe way as the alarm engine ([NextTriggerCalculator.pastOccurrencesBefore]),
 * never from stored offsets, so a clock jump or DST transition cannot make an
 * occurrence vanish or double-count. An occurrence counts as missed only once
 * [GRACE_MILLIS] have passed since its instant, so the pass never races a
 * reminder the user is still deciding about. An occurrence that predates the
 * schedule itself ([FeedingSchedule.createdAt], TASK-14) is never marked:
 * the window lookback must not invent history for a schedule that did not
 * exist yet. Rows stamped 0 (migrated from v2, seeded) are exempt.
 *
 * Idempotent by construction: an occurrence that already has any log row
 * (FED, SKIPPED, LATE, or a previous MISSED) is skipped, so repeated runs —
 * daily worker tick, app start, boot — change nothing the second time.
 *
 * A start enqueues the one-per-start pass and the daily periodic pass at the
 * same time, and WorkManager may run both immediately. [mutex] serializes
 * passes in this process so their read-decide-insert steps cannot interleave
 * (two passes reading before either inserts would otherwise double-mark an
 * occurrence). The app is single-process, so a process-level mutex is
 * sufficient; a database unique constraint on (scheduleId, plannedAt) would
 * additionally cover hypothetical multi-process runs.
 *
 * The trailing [ReminderScheduler.rescheduleAll] is also the healing pass for
 * the force-stop edge (documented in AGENTS.md): force-stop cancels the
 * app's alarms and WorkManager jobs OS-side, and the next app start / boot /
 * worker run re-arms everything from the schedule table.
 */
class ReconcileMissedFeedings @Inject constructor(
    private val logRepository: LogRepository,
    private val scheduleRepository: ScheduleRepository,
    private val reminderScheduler: ReminderScheduler,
    private val quietHoursStore: QuietHoursStore,
) {
    suspend operator fun invoke(
        now: LocalDateTime = LocalDateTime.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): ReconcileResult = mutex.withLock {
        val nowMillis = now.atZone(zone).toInstant().toEpochMilli()
        val missedCutoff = nowMillis - GRACE_MILLIS
        val windowStartMillis = now.toLocalDate()
            .minusDays(WINDOW_DAYS.toLong())
            .atTime(LocalTime.MIDNIGHT)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        val knownOccurrences = logRepository.getLogsSince(windowStartMillis)
            .mapTo(mutableSetOf()) { it.scheduleId to it.plannedAt }
        val quietHours = quietHoursStore.observe().first()

        val missed = mutableListOf<FeedingLog>()
        for (schedule in scheduleRepository.observeEnabledSchedules().first()) {
            // Quiet hours (T3.5): the scheduler never reminds a schedule
            // whose feeding time falls in the window, so the reconcile pass
            // must never mark its occurrences MISSED either — the user opted
            // out of both for that window. Wall-clock comparison, so DST
            // transitions shift nothing.
            if (quietHours.contains(schedule.timeOfDay)) continue
            for (occurrence in NextTriggerCalculator.pastOccurrencesBefore(schedule, now, WINDOW_DAYS)) {
                val occurrenceMillis = occurrence.atZone(zone).toInstant().toEpochMilli()
                // createdAt guard (TASK-14): never mark an occurrence from
                // before the schedule existed. createdAt = 0 (legacy/seeded
                // rows) never trips this, so pre-fix schedules keep the full
                // window. An occurrence exactly at createdAt still counts —
                // the schedule existed when it fired.
                if (occurrenceMillis < schedule.createdAt) continue
                if (occurrenceMillis > missedCutoff) continue
                val key = schedule.id to occurrenceMillis
                // Set.add doubles as the within-run duplicate guard.
                if (!knownOccurrences.add(key)) continue
                missed += FeedingLog(
                    scheduleId = schedule.id,
                    petId = schedule.petId,
                    plannedAt = occurrenceMillis,
                    actualAt = null,
                    status = FeedingStatus.MISSED,
                    note = null,
                )
            }
        }
        missed.forEach { logRepository.insertLog(it) }

        reminderScheduler.rescheduleAll()
        ReconcileResult(markedMissed = missed.size)
    }

    data class ReconcileResult(val markedMissed: Int)

    companion object {
        // Serializes concurrent passes in this process; see the class KDoc.
        private val mutex = Mutex()

        /** How far back a single pass looks for unlogged occurrences. */
        const val WINDOW_DAYS = 7

        /** Don't call an occurrence missed until this long after its instant. */
        const val GRACE_MILLIS = 30 * 60 * 1000L
    }
}
