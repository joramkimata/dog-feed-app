package tz.co.izwebgroup.dogfeed.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.repository.PetRepository
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.usecase.UpsertSchedule
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject

/** Mockup 02 defaults for a new schedule: 6:30 PM, weekdays, 180 g of dry food. */
private val DEFAULT_TIME: LocalTime = LocalTime.of(18, 30)
private const val DEFAULT_PORTION_GRAMS = 180
private val DEFAULT_DAYS = setOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
)

/**
 * Form state for the schedule editor (T3.2, mockup 02_new_feeding).
 *
 * Error strings are derived from the values and only *shown* once [showErrors]
 * is set (a save was attempted); fixing the underlying field clears the error
 * on the next recomposition without another save attempt.
 */
data class ScheduleEditorState(
    val isEdit: Boolean = false,
    val timeOfDay: LocalTime = DEFAULT_TIME,
    val repeatDays: Set<DayOfWeek> = DEFAULT_DAYS,
    val portionGrams: Int = DEFAULT_PORTION_GRAMS,
    val foodType: FoodType = FoodType.DRY,
    val petId: Long? = null,
    /** Live list backing the "For pet" dropdown. */
    val pets: List<Pet> = emptyList(),
    val notes: String = "",
    /** Preserved across an edit so saving never silently re-enables a paused schedule. */
    val enabled: Boolean = true,
    val showErrors: Boolean = false,
) {
    val daysError: String?
        get() = if (repeatDays.isEmpty()) "Pick at least one day." else null

    val portionError: String?
        get() = if (portionGrams <= 0) "Portion must be more than 0 g." else null

    val petError: String?
        get() = if (petId == null) "Choose which pet this feeding is for." else null

    val isValid: Boolean
        get() = daysError == null && portionError == null && petError == null
}

/**
 * Create + edit modes keyed off the nav route argument: absent `scheduleId`
 * is create (insert on save), present is edit (prefill from the stored
 * schedule, update on save). Saving goes through [UpsertSchedule], which is
 * what re-arms the alarm downstream — this class never touches the scheduler.
 */
@HiltViewModel
class ScheduleEditorViewModel @Inject constructor(
    private val scheduleRepository: ScheduleRepository,
    petRepository: PetRepository,
    private val upsertSchedule: UpsertSchedule,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val scheduleId: Long? = savedStateHandle.get(SAVED_STATE_KEY_SCHEDULE_ID)

    private val _state = MutableStateFlow(ScheduleEditorState(isEdit = scheduleId != null))
    val state: StateFlow<ScheduleEditorState> = _state.asStateFlow()

    /** Emits the saved schedule id; the screen pops back on it. */
    private val _saved = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    val saved: SharedFlow<Long> = _saved.asSharedFlow()

    init {
        viewModelScope.launch {
            launch {
                petRepository.observePets().collect { pets ->
                    _state.update { it.copy(pets = pets) }
                }
            }
            val id = scheduleId
            if (id != null) prefill(id)
        }
    }

    private suspend fun prefill(id: Long) {
        val schedule = scheduleRepository.getSchedule(id) ?: return
        _state.update {
            it.copy(
                timeOfDay = schedule.timeOfDay,
                repeatDays = repeatDaysFromBits(schedule.repeatDays),
                portionGrams = schedule.portionGrams,
                foodType = schedule.foodType,
                petId = schedule.petId,
                notes = schedule.notes.orEmpty(),
                enabled = schedule.enabled,
            )
        }
    }

    fun onTimeChanged(time: LocalTime) = _state.update { it.copy(timeOfDay = time) }

    fun toggleDay(day: DayOfWeek) = _state.update {
        val days = if (day in it.repeatDays) it.repeatDays - day else it.repeatDays + day
        it.copy(repeatDays = days)
    }

    /** Portion stepper: mockup's minus/plus squares step by 10 g, floored at 0. */
    fun stepPortion(deltaGrams: Int) = _state.update {
        it.copy(portionGrams = (it.portionGrams + deltaGrams).coerceAtLeast(0))
    }

    fun selectFoodType(foodType: FoodType) = _state.update { it.copy(foodType = foodType) }

    fun selectPet(petId: Long) = _state.update { it.copy(petId = petId) }

    fun onNotesChanged(notes: String) = _state.update { it.copy(notes = notes) }

    fun save() {
        val current = _state.value
        val petId = current.petId
        if (!current.isValid || petId == null) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        viewModelScope.launch {
            val id = upsertSchedule(
                FeedingSchedule(
                    id = scheduleId ?: 0L,
                    petId = petId,
                    timeOfDay = current.timeOfDay,
                    repeatDays = current.repeatDays.toRepeatDayBits(),
                    portionGrams = current.portionGrams,
                    foodType = current.foodType,
                    enabled = current.enabled,
                    notes = current.notes.trim().takeIf { note -> note.isNotEmpty() },
                ),
            )
            _saved.tryEmit(id)
        }
    }

    companion object {
        /** Nav argument name; the route is `scheduleEditor/{scheduleId}`. */
        const val SAVED_STATE_KEY_SCHEDULE_ID = "scheduleId"
    }
}
