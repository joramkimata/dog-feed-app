package tz.co.izwebgroup.dogfeed.domain.usecase

import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.domain.StreakCalculator
import java.time.LocalDate
import javax.inject.Inject

/**
 * Current feeding streak in days for the Home streak card (mockup 01).
 * Semantics live in [StreakCalculator]; this use case just loads the logs
 * (optionally for one pet — the mockup's card is pet-specific).
 */
class ComputeStreak @Inject constructor(
    private val logRepository: LogRepository,
) {
    suspend operator fun invoke(
        petId: Long? = null,
        today: LocalDate = LocalDate.now(),
    ): Int {
        val logs = logRepository.getLogsSince(fromMillis = 0L, petId = petId)
        return StreakCalculator.computeStreak(logs, today)
    }
}
