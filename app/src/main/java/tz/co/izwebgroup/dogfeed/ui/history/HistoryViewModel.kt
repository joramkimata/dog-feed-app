package tz.co.izwebgroup.dogfeed.ui.history

import androidx.lifecycle.ViewModel
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.data.repository.PetRepository
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/** History list filter selected by the chip row (mockup 03: All / This week / per pet). */
sealed interface HistoryFilter {
    data object All : HistoryFilter
    data object ThisWeek : HistoryFilter
    data class ForPet(val petId: Long) : HistoryFilter
}

/** One chip in the filter row; [filter] decides what the list queries. */
data class HistoryChip(val label: String, val filter: HistoryFilter)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val logRepository: LogRepository,
    private val petRepository: PetRepository,
    private val scheduleRepository: ScheduleRepository,
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow<HistoryFilter>(HistoryFilter.All)
    val selectedFilter: StateFlow<HistoryFilter> = _selectedFilter.asStateFlow()

    val chips: Flow<List<HistoryChip>> = petRepository.observePets().map { pets ->
        listOf(
            HistoryChip("All", HistoryFilter.All),
            HistoryChip("This week", HistoryFilter.ThisWeek),
        ) + pets.map { HistoryChip(it.name, HistoryFilter.ForPet(it.id)) }
    }

    fun onFilterSelected(chip: HistoryChip) {
        _selectedFilter.value = chip.filter
    }

    /**
     * Newest-first paged history for the selected filter. Selecting a chip
     * swaps the [flatMapLatest] source, so the pager re-queries with the new
     * bounds; the screen collects this exactly once via collectAsLazyPagingItems.
     */
    val pagedHistory: Flow<PagingData<FeedingLog>> = _selectedFilter.flatMapLatest { filter ->
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false)) {
            val today = LocalDate.now()
            logRepository.observeHistory(
                petId = filter.petId(),
                from = filter.fromDay(today),
                to = filter.toDay(today),
            )
        }.flow
    }

    /** Pet/schedule references the paged bare logs need to render rows. */
    val lookup: Flow<HistoryLookup> = combine(
        petRepository.observePets(),
        scheduleRepository.observeAllSchedules(),
    ) { pets, schedules ->
        HistoryLookup(
            petsById = pets.associateBy { it.id },
            schedulesById = schedules.associateBy { it.id },
        )
    }

    /**
     * This week's summary card data, independent of the selected filter.
     * Cold on purpose: each collection (re-entering the screen) recomputes
     * from the logs stored since Monday, so it also picks up rows the
     * reconcile worker wrote after the last visit.
     */
    val weeklySummary: Flow<WeeklySummary> = flow {
        val today = LocalDate.now()
        val weekStart = today.with(DayOfWeek.MONDAY)
        val pets = petRepository.observePets().first()
        val logs = logRepository.getLogsSince(weekStart.startOfDayMillis())
        emit(HistorySummarizer.summarize(logs, pets, today))
    }

    companion object {
        private const val PAGE_SIZE = 20
    }
}

private fun HistoryFilter.petId(): Long? = when (this) {
    is HistoryFilter.ForPet -> petId
    else -> null
}

/** "This week" is the current ISO week: Monday through today, both inclusive. */
private fun HistoryFilter.fromDay(today: LocalDate): LocalDate? = when (this) {
    HistoryFilter.ThisWeek -> today.with(DayOfWeek.MONDAY)
    else -> null
}

private fun HistoryFilter.toDay(today: LocalDate): LocalDate? = when (this) {
    HistoryFilter.ThisWeek -> today
    else -> null
}

private fun LocalDate.startOfDayMillis(): Long =
    ZonedDateTime.of(this, LocalTime.MIDNIGHT, ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
