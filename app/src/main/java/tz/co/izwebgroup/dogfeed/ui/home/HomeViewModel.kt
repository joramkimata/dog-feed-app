package tz.co.izwebgroup.dogfeed.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import tz.co.izwebgroup.dogfeed.data.local.dao.TimelineEntry
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.data.repository.PetRepository
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.model.TimelineItem
import tz.co.izwebgroup.dogfeed.domain.usecase.ComputeStreak
import tz.co.izwebgroup.dogfeed.domain.usecase.LogFeed
import tz.co.izwebgroup.dogfeed.domain.usecase.LogFeedRequest
import tz.co.izwebgroup.dogfeed.domain.usecase.ObserveNextFeed
import tz.co.izwebgroup.dogfeed.domain.usecase.ObserveTodayTimeline
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Drives the Home dashboard (mockup 01). The timeline, pets and schedules
 * arrive as Room-backed flows, so logging a feeding updates the screen the
 * moment the write lands; the hero card additionally re-resolves on a tick
 * (and after every data change) because [ObserveNextFeed] is a one-shot query,
 * not a flow, and its countdown depends on the current time.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val observeNextFeed: ObserveNextFeed,
    observeTodayTimeline: ObserveTodayTimeline,
    private val computeStreak: ComputeStreak,
    private val logFeed: LogFeed,
    private val logRepository: LogRepository,
    petRepository: PetRepository,
    scheduleRepository: ScheduleRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        val today = LocalDate.now()
        viewModelScope.launch {
            combine(
                observeTodayTimeline(today),
                logRepository.observeTimeline(today),
                petRepository.observePets(),
                scheduleRepository.observeAllSchedules(),
            ) { timeline, entries, pets, schedules ->
                HomeData(timeline, entries, pets, schedules)
            }
                .collect { data ->
                    _state.update { current ->
                        current.copy(
                            timeline = data.timeline,
                            pets = data.pets,
                            schedules = data.schedules,
                            actualAtByLogId = data.entries.mapNotNull { entry ->
                                entry.log.actualAt?.let { entry.log.id to it }
                            }.toMap(),
                        )
                    }
                    // The hero and the streak come from one-shot queries that
                    // are not part of the timeline flow, so refresh them with
                    // every data change as well as on the tick below.
                    refreshStreak()
                    refreshNextFeed()
                }
        }
        viewModelScope.launch {
            while (isActive) {
                refreshNextFeed()
                delay(TICK_INTERVAL_MS)
            }
        }
    }

    /**
     * Quick-log dialog on a timeline row. [TimelineItem.logId] wins when the
     * row is already logged (corrects it in place); derived UPCOMING rows are
     * logged against their schedule occurrence instead.
     */
    fun quickLog(item: TimelineItem, status: FeedingStatus) {
        viewModelScope.launch {
            logFeed(
                LogFeedRequest(
                    logId = item.logId,
                    scheduleId = item.scheduleId,
                    petId = item.petId,
                    status = status,
                ),
            )
        }
    }

    /** FAB bottom sheet: a new log, tied to one of the pet's schedules or ad-hoc. */
    fun logFed(petId: Long, scheduleId: Long?, status: FeedingStatus, note: String?) {
        viewModelScope.launch {
            logFeed(
                LogFeedRequest(
                    scheduleId = scheduleId,
                    petId = petId,
                    status = status,
                    note = note?.trim()?.ifEmpty { null },
                ),
            )
        }
    }

    private suspend fun refreshStreak() {
        val pets = _state.value.pets
        val streak = computeStreak(
            petId = if (pets.size == 1) pets.single().id else null,
            today = LocalDate.now(),
        )
        _state.update {
            it.copy(streakDays = streak, streakPetName = pets.singleOrNull()?.name)
        }
    }

    private suspend fun refreshNextFeed() {
        val now = LocalDateTime.now()
        _state.update { it.copy(now = now, nextFeed = observeNextFeed(now)) }
    }

    private data class HomeData(
        val timeline: List<TimelineItem>,
        val entries: List<TimelineEntry>,
        val pets: List<Pet>,
        val schedules: List<FeedingSchedule>,
    )

    private companion object {
        /** Hero countdown re-resolves at most every 15s (spec: refresh <= 30s). */
        const val TICK_INTERVAL_MS = 15_000L
    }
}
