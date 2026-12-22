package tz.co.izwebgroup.dogfeed.ui.home

import android.os.Looper
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.domain.FakePetRepository
import tz.co.izwebgroup.dogfeed.domain.FakeReminderScheduler
import tz.co.izwebgroup.dogfeed.domain.FakeScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.epochMillis
import tz.co.izwebgroup.dogfeed.domain.feedingLog
import tz.co.izwebgroup.dogfeed.domain.logOnDay
import tz.co.izwebgroup.dogfeed.domain.schedule
import tz.co.izwebgroup.dogfeed.domain.usecase.ComputeStreak
import tz.co.izwebgroup.dogfeed.domain.usecase.LogFeed
import tz.co.izwebgroup.dogfeed.domain.usecase.ObserveNextFeed
import tz.co.izwebgroup.dogfeed.domain.usecase.ObserveTodayTimeline
import tz.co.izwebgroup.dogfeed.domain.model.TimelineStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * HomeViewModel behaviour on Robolectric: the fakes emit through state flows
 * and the view model's scope runs on the (already-current) main dispatcher,
 * so writes propagate without a scheduler override; [awaitState] additionally
 * idles the looper in case a hop gets posted. The point of the suite is the
 * brief's done-criterion: logging through the ViewModel updates the timeline
 * the moment the write lands.
 */
@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {

    private val today = LocalDate.now()
    private val bella = Pet(id = 1L, name = "Bella", photoUri = null, notes = null)
    private val rex = Pet(id = 2L, name = "Rex", photoUri = null, notes = null)
    private val breakfast = schedule(id = 1L, timeOfDay = LocalTime.of(7, 30), portionGrams = 180)
    private val lunch = schedule(id = 2L, timeOfDay = LocalTime.of(12, 30), portionGrams = 120)
    private val dinner = schedule(id = 3L, timeOfDay = LocalTime.of(18, 0), portionGrams = 180)

    private lateinit var petRepository: FakePetRepository
    private lateinit var scheduleRepository: FakeScheduleRepository
    private lateinit var logRepository: TestLogRepository
    private lateinit var reminderScheduler: FakeReminderScheduler
    private lateinit var viewModel: HomeViewModel

    @Before
    fun setUp() {
        petRepository = FakePetRepository()
        scheduleRepository = FakeScheduleRepository()
        logRepository = TestLogRepository(petRepository, scheduleRepository)
        reminderScheduler = FakeReminderScheduler()
        viewModel = newViewModel()
    }

    private fun newViewModel(
        pets: FakePetRepository = petRepository,
        schedules: FakeScheduleRepository = scheduleRepository,
        logs: TestLogRepository = logRepository,
        scheduler: FakeReminderScheduler = reminderScheduler,
    ) = HomeViewModel(
        observeNextFeed = ObserveNextFeed(schedules, pets),
        observeTodayTimeline = ObserveTodayTimeline(logs, schedules, pets),
        computeStreak = ComputeStreak(logs),
        logFeed = LogFeed(logs, schedules, scheduler),
        logRepository = logs,
        petRepository = pets,
        scheduleRepository = schedules,
    )

    // region initial load

    @Test
    fun `initial state merges logged and upcoming rows with pets schedules and hero`() {
        petRepository.seed(bella)
        scheduleRepository.seed(breakfast, lunch, dinner)
        logRepository.seed(
            feedingLog(
                id = 10L,
                scheduleId = 1L,
                plannedAt = epochMillis(today, LocalTime.of(7, 30)),
                status = FeedingStatus.FED,
                actualAt = epochMillis(today, LocalTime.of(7, 32)),
            ),
            feedingLog(
                id = 11L,
                scheduleId = 2L,
                plannedAt = epochMillis(today, LocalTime.of(12, 30)),
                status = FeedingStatus.SKIPPED,
            ),
        )

        val state = awaitState("timeline with 3 rows") { it.timeline.size == 3 }
        assertEquals(TimelineStatus.FED, state.timeline[0].status)
        assertEquals(TimelineStatus.SKIPPED, state.timeline[1].status)
        assertEquals(TimelineStatus.UPCOMING, state.timeline[2].status)
        assertEquals(epochMillis(today, LocalTime.of(7, 32)), state.actualAtByLogId[10L])
        assertNull(state.actualAtByLogId[11L])
        assertEquals(listOf(bella), state.pets)
        assertEquals(3, state.schedules.size)
        assertFalse(state.isEmpty)
        assertEquals("B", state.avatarInitial)

        val nextFeed = state.nextFeed
        assertNotNull(nextFeed)
        assertTrue(nextFeed!!.nextAt.isAfter(LocalDateTime.now()))
        assertTrue(state.heroTitle.orEmpty().startsWith("Bella"))
        assertTrue(state.countdownText.startsWith("in ") || state.countdownText == "Now")
    }

    // endregion

    // region quick-log from a timeline row

    @Test
    fun `quick log on an upcoming row inserts a schedule log and the timeline updates in place`() {
        petRepository.seed(bella)
        scheduleRepository.seed(breakfast, lunch, dinner)
        val upcoming = awaitState("derived upcoming row") { state ->
            state.timeline.any { it.status == TimelineStatus.UPCOMING }
        }.timeline.first { it.status == TimelineStatus.UPCOMING }

        viewModel.quickLog(upcoming, FeedingStatus.FED)

        val state = awaitState("row flipped to FED") { state ->
            state.timeline.any {
                it.plannedAtMillis == upcoming.plannedAtMillis && it.status == TimelineStatus.FED
            }
        }
        val row = state.timeline.first { it.plannedAtMillis == upcoming.plannedAtMillis }
        assertNotNull(row.logId)

        val inserted = logRepository.insertedLogs.single()
        assertEquals(upcoming.scheduleId, inserted.scheduleId)
        assertEquals(bella.id, inserted.petId)
        assertEquals(FeedingStatus.FED, inserted.status)
        assertEquals(upcoming.plannedAtMillis, inserted.plannedAt)
        assertNotNull(inserted.actualAt)
        // The refreshed row renders the mockup's "… · Fed at HH:mm" sub-line.
        assertTrue(HomeUiState.rowSubLine(row, inserted.actualAt).contains("Fed at"))
        assertTrue(logRepository.markLoggedCalls.isEmpty())
        assertEquals(listOf(upcoming.scheduleId), reminderScheduler.onFeedLoggedCalls)
    }

    @Test
    fun `quick log skipped on a logged row corrects it in place without inserting`() {
        petRepository.seed(bella)
        scheduleRepository.seed(breakfast, lunch, dinner)
        logRepository.seed(
            feedingLog(
                id = 10L,
                scheduleId = 1L,
                plannedAt = epochMillis(today, LocalTime.of(7, 30)),
                status = FeedingStatus.FED,
                actualAt = epochMillis(today, LocalTime.of(7, 32)),
            ),
        )
        val row = awaitState("logged breakfast row") { state ->
            state.timeline.any { it.logId == 10L }
        }.timeline.first { it.logId == 10L }

        viewModel.quickLog(row, FeedingStatus.SKIPPED)

        val state = awaitState("row flipped to SKIPPED") { state ->
            state.timeline.first { it.logId == 10L }.status == TimelineStatus.SKIPPED
        }
        assertEquals(TimelineStatus.SKIPPED, state.timeline.first { it.logId == 10L }.status)
        val call = logRepository.markLoggedCalls.single()
        assertEquals(10L, call.logId)
        assertEquals(FeedingStatus.SKIPPED, call.status)
        assertNull(call.actualAtMillis)
        assertTrue(logRepository.insertedLogs.isEmpty())
    }

    // endregion

    // region FAB bottom-sheet logging

    @Test
    fun `log fed tied to a schedule inserts today's occurrence and refreshes the timeline`() {
        petRepository.seed(bella)
        scheduleRepository.seed(breakfast, lunch, dinner)

        viewModel.logFed(petId = bella.id, scheduleId = lunch.id, status = FeedingStatus.FED, note = "  extra crispy  ")

        val state = awaitState("lunch row logged") { state ->
            state.timeline.any {
                it.scheduleId == lunch.id && it.status == TimelineStatus.FED && it.logId != null
            }
        }
        assertNotNull(state.timeline.first { it.scheduleId == lunch.id && it.logId != null })
        val inserted = logRepository.insertedLogs.single()
        assertEquals(lunch.id, inserted.scheduleId)
        assertEquals(bella.id, inserted.petId)
        assertEquals(FeedingStatus.FED, inserted.status)
        assertEquals(epochMillis(today, LocalTime.of(12, 30)), inserted.plannedAt)
        assertEquals("extra crispy", inserted.note)
        assertEquals(listOf(lunch.id), reminderScheduler.onFeedLoggedCalls)
    }

    @Test
    fun `ad-hoc log fed inserts without a schedule and joins the timeline`() {
        petRepository.seed(bella)
        scheduleRepository.seed(breakfast, lunch, dinner)

        viewModel.logFed(petId = bella.id, scheduleId = null, status = FeedingStatus.SKIPPED, note = "   ")

        val state = awaitState("ad-hoc row joins the timeline") { it.timeline.size == 4 }
        val inserted = logRepository.insertedLogs.single()
        assertNull(inserted.scheduleId)
        assertEquals(bella.id, inserted.petId)
        assertEquals(FeedingStatus.SKIPPED, inserted.status)
        assertNull(inserted.actualAt)
        // Blank notes are dropped, not stored as whitespace.
        assertNull(inserted.note)
        assertEquals(listOf<Long?>(null), reminderScheduler.onFeedLoggedCalls)
        // The ad-hoc row is unplanned-by-schedule but still rendered.
        assertTrue(state.timeline.any { it.logId == inserted.id && it.scheduleId == null })
    }

    // endregion

    // region streak

    @Test
    fun `streak uses the single pet's id and names it on the card`() {
        petRepository.seed(bella)
        scheduleRepository.seed(breakfast)
        logRepository.seed(
            logOnDay(today, id = 1L),
            logOnDay(today.minusDays(1), id = 2L),
            logOnDay(today.minusDays(2), id = 3L),
        )

        val state = awaitState("3-day streak") { it.streakDays == 3 }
        assertEquals(3, state.streakDays)
        assertEquals("Bella", state.streakPetName)
        assertTrue(state.showStreak)
        assertEquals("Bella has been fed on time every day this week", state.streakSubtitle)
    }

    @Test
    fun `multi-pet setup streaks across all pets and drops the pet name`() {
        petRepository.seed(bella, rex)
        scheduleRepository.seed(breakfast, breakfast.copy(id = 4L, petId = rex.id))
        logRepository.seed(
            logOnDay(today, petId = bella.id, id = 1L),
            logOnDay(today, petId = rex.id, id = 2L),
        )

        val state = awaitState("shared 1-day streak") { it.streakDays == 1 }
        assertNull(state.streakPetName)
        assertEquals("Fed on time every day this week", state.streakSubtitle)
        assertTrue(state.multiPetToday)
    }

    // endregion

    // region empty state

    @Test
    fun `no pets at all is the empty state`() {
        val state = awaitState("empty") { it.isEmpty }
        assertTrue(state.pets.isEmpty())
        assertNull(state.avatarInitial)
        assertNull(state.nextFeed)
    }

    @Test
    fun `pets without any enabled schedule is the empty state`() {
        petRepository.seed(bella)
        scheduleRepository.seed(breakfast.copy(enabled = false))

        val state = awaitState("empty") { it.isEmpty }
        assertEquals(listOf(bella), state.pets)
        assertEquals("B", state.avatarInitial)
    }

    // endregion

    /**
     * Polls the state flow until [predicate] holds, idling Robolectric's main
     * looper between polls so posted (rather than inline) hops still run.
     */
    private fun awaitState(
        description: String,
        timeoutMs: Long = 3_000,
        predicate: (HomeUiState) -> Boolean,
    ): HomeUiState {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            val state = viewModel.state.value
            if (predicate(state)) return state
            check(System.nanoTime() < deadline) { "Timed out waiting for $description" }
            Thread.sleep(5)
        }
    }
}
