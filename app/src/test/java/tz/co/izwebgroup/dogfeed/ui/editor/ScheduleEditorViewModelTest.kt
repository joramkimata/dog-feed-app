package tz.co.izwebgroup.dogfeed.ui.editor

import androidx.lifecycle.SavedStateHandle
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.domain.ALL_DAYS
import tz.co.izwebgroup.dogfeed.domain.FakePetRepository
import tz.co.izwebgroup.dogfeed.domain.FakeReminderScheduler
import tz.co.izwebgroup.dogfeed.domain.FakeScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.usecase.UpsertSchedule
import tz.co.izwebgroup.dogfeed.domain.schedule
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * T3.2 editor logic: create/edit modes, prefill, validation gating, and the
 * save round trip through the real [UpsertSchedule] on the domain fakes.
 */
class ScheduleEditorViewModelTest {

    private val petRepository = FakePetRepository()
    private val scheduleRepository = FakeScheduleRepository()
    private val reminderScheduler = FakeReminderScheduler()
    private val upsertSchedule = UpsertSchedule(scheduleRepository, reminderScheduler)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(scheduleId: Long? = null) = ScheduleEditorViewModel(
        scheduleRepository = scheduleRepository,
        petRepository = petRepository,
        upsertSchedule = upsertSchedule,
        savedStateHandle = SavedStateHandle(
            scheduleId?.let { mapOf(ScheduleEditorViewModel.SAVED_STATE_KEY_SCHEDULE_ID to it) }
                ?: emptyMap(),
        ),
    )

    private fun seedBella() = petRepository.seed(Pet(id = 3L, name = "Bella", photoUri = null, notes = null))

    // ---------- create mode ----------

    @Test
    fun `create mode starts from the mockup defaults`() = runTest {
        val state = viewModel().state.value

        assertFalse(state.isEdit)
        assertEquals(LocalTime.of(18, 30), state.timeOfDay)
        assertEquals(
            setOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
            ),
            state.repeatDays,
        )
        assertEquals(180, state.portionGrams)
        assertEquals(FoodType.DRY, state.foodType)
        assertNull(state.petId)
        assertEquals("", state.notes)
        // A fresh form only misses the pet; days and portion start valid.
        assertNull(state.daysError)
        assertNull(state.portionError)
        assertEquals("Choose which pet this feeding is for.", state.petError)
        assertFalse(state.isValid)
    }

    @Test
    fun `pet list flows into the dropdown state`() = runTest {
        seedBella()
        assertEquals(listOf("Bella"), viewModel().state.value.pets.map { it.name })
    }

    @Test
    fun `save in create mode inserts through UpsertSchedule and emits the id`() = runTest {
        seedBella()
        val viewModel = viewModel()
        val savedIds = mutableListOf<Long>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler), start = CoroutineStart.UNDISPATCHED) {
            viewModel.saved.collect { savedIds.add(it) }
        }

        viewModel.selectPet(3L)
        viewModel.onTimeChanged(LocalTime.of(7, 5))
        viewModel.onNotesChanged("  Soak kibble in warm water  ")
        viewModel.stepPortion(10)
        viewModel.selectFoodType(FoodType.WET)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(listOf(1L), savedIds)
        assertEquals(listOf(1L), reminderScheduler.rescheduleCalls)
        val stored = scheduleRepository.getSchedule(1L)
        assertEquals(3L, stored?.petId)
        assertEquals(LocalTime.of(7, 5), stored?.timeOfDay)
        assertEquals(190, stored?.portionGrams)
        assertEquals(FoodType.WET, stored?.foodType)
        assertEquals(
            setOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
            ).toRepeatDayBits(),
            stored?.repeatDays,
        )
        assertEquals("Soak kibble in warm water", stored?.notes)
        assertTrue(stored?.enabled ?: false)
    }

    @Test
    fun `blank notes are stored as null`() = runTest {
        seedBella()
        val viewModel = viewModel()
        viewModel.selectPet(3L)
        viewModel.onNotesChanged("   ")
        viewModel.save()
        advanceUntilIdle()

        assertNull(scheduleRepository.getSchedule(1L)?.notes)
    }

    // ---------- edit mode ----------

    @Test
    fun `edit mode prefills from the stored schedule`() = runTest {
        scheduleRepository.seed(
            schedule(
                id = 7L,
                petId = 3L,
                timeOfDay = LocalTime.of(8, 15),
                repeatDays = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY).toRepeatDayBits(),
                portionGrams = 120,
                foodType = FoodType.RAW,
                enabled = false,
            ).copy(notes = "Warm only"),
        )

        val state = viewModel(scheduleId = 7L).state.value

        assertTrue(state.isEdit)
        assertEquals(LocalTime.of(8, 15), state.timeOfDay)
        assertEquals(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), state.repeatDays)
        assertEquals(120, state.portionGrams)
        assertEquals(FoodType.RAW, state.foodType)
        assertEquals(3L, state.petId)
        assertEquals("Warm only", state.notes)
        assertFalse(state.enabled)
    }

    @Test
    fun `save in edit mode updates the same schedule and preserves enabled`() = runTest {
        seedBella()
        scheduleRepository.seed(
            schedule(id = 7L, petId = 3L, timeOfDay = LocalTime.of(8, 0), enabled = false),
        )
        val viewModel = viewModel(scheduleId = 7L)
        val savedIds = mutableListOf<Long>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler), start = CoroutineStart.UNDISPATCHED) {
            viewModel.saved.collect { savedIds.add(it) }
        }

        viewModel.onTimeChanged(LocalTime.of(9, 45))
        viewModel.save()
        advanceUntilIdle()

        assertEquals(listOf(7L), savedIds)
        assertEquals(listOf(7L), reminderScheduler.rescheduleCalls)
        val stored = scheduleRepository.getSchedule(7L)
        assertEquals(LocalTime.of(9, 45), stored?.timeOfDay)
        assertEquals(ALL_DAYS, stored?.repeatDays) // untouched fields round-trip
        assertFalse(stored?.enabled ?: true) // editing must not silently re-enable
        assertNull("no second schedule was inserted", scheduleRepository.getSchedule(8L))
    }

    // ---------- validation ----------

    @Test
    fun `save without a pet shows the pet error and stores nothing`() = runTest {
        val viewModel = viewModel()
        val savedIds = mutableListOf<Long>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler), start = CoroutineStart.UNDISPATCHED) {
            viewModel.saved.collect { savedIds.add(it) }
        }

        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.showErrors)
        assertEquals("Choose which pet this feeding is for.", viewModel.state.value.petError)
        assertTrue(savedIds.isEmpty())
        assertTrue(reminderScheduler.rescheduleCalls.isEmpty())
    }

    @Test
    fun `selecting a pet clears the pet error`() = runTest {
        seedBella()
        val viewModel = viewModel()
        viewModel.save() // surfaces errors first
        assertTrue(viewModel.state.value.showErrors)

        viewModel.selectPet(3L)
        assertNull(viewModel.state.value.petError)
        assertTrue(viewModel.state.value.isValid)
    }

    @Test
    fun `deselecting every day blocks the save with the days error`() = runTest {
        seedBella()
        val viewModel = viewModel()
        viewModel.selectPet(3L)
        viewModel.state.value.repeatDays.forEach(viewModel::toggleDay)

        viewModel.save()
        advanceUntilIdle()

        assertEquals("Pick at least one day.", viewModel.state.value.daysError)
        assertTrue(reminderScheduler.rescheduleCalls.isEmpty())
    }

    @Test
    fun `portion stepper steps by 10 grams and floors at zero with an error`() = runTest {
        val viewModel = viewModel()

        viewModel.stepPortion(10)
        assertEquals(190, viewModel.state.value.portionGrams)
        viewModel.stepPortion(-10)
        assertEquals(180, viewModel.state.value.portionGrams)

        repeat(20) { viewModel.stepPortion(-10) }
        assertEquals(0, viewModel.state.value.portionGrams)
        assertEquals("Portion must be more than 0 g.", viewModel.state.value.portionError)

        viewModel.save()
        assertTrue(viewModel.state.value.showErrors)
        assertTrue(reminderScheduler.rescheduleCalls.isEmpty())
    }

    @Test
    fun `food type and time changes stick`() = runTest {
        val viewModel = viewModel()
        viewModel.selectFoodType(FoodType.TREATS)
        viewModel.onTimeChanged(LocalTime.of(22, 30))

        assertEquals(FoodType.TREATS, viewModel.state.value.foodType)
        assertEquals(LocalTime.of(22, 30), viewModel.state.value.timeOfDay)
    }
}
