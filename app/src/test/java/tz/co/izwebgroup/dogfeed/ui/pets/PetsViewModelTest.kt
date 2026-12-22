package tz.co.izwebgroup.dogfeed.ui.pets

import android.net.Uri
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.domain.FakePetRepository
import tz.co.izwebgroup.dogfeed.domain.FakeScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.schedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalTime

/**
 * T3.4 Pets screen logic: card rows with per-pet next feed, add/edit sheet
 * persistence through the repository, photo-pick cleanup, and delete with
 * confirm. Runs on Robolectric only for `Uri`; the repositories and photo
 * store are fakes, and `Dispatchers.setMain(Unconfined)` makes every
 * viewModelScope launch run synchronously, so assertions read
 * `uiState.value` directly.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PetsViewModelTest {

    private val petRepository = FakePetRepository()
    private val scheduleRepository = FakeScheduleRepository()
    private val photoStore = FakePetPhotoStore()
    private lateinit var viewModel: PetsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        viewModel = PetsViewModel(petRepository, scheduleRepository, photoStore)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun seedBella(photoUri: String? = null) =
        petRepository.seed(Pet(id = 1L, name = "Bella", photoUri = photoUri, notes = "Golden Retriever · 3 yrs"))

    // ---------- rows / next feed ----------

    @Test
    fun `row shows the pet's daily schedule time as next feed`() {
        seedBella()
        // One daily schedule per pet: the next occurrence is always that
        // wall-clock time, whatever time of day the test runs.
        scheduleRepository.seed(schedule(id = 1L, petId = 1L, timeOfDay = LocalTime.of(7, 30)))

        val row = viewModel.uiState.value.rows.single()
        assertEquals("Bella", row.pet.name)
        assertNotNull(row.nextFeedAt)
        assertEquals(LocalTime.of(7, 30), row.nextFeedAt!!.toLocalTime())
        assertTrue(row.nextFeedAt!!.isAfter(java.time.LocalDateTime.now()))
        assertEquals(0, row.tintIndex)
    }

    @Test
    fun `disabled schedules never become the next feed`() {
        seedBella()
        scheduleRepository.seed(
            // An earlier disabled slot must lose to the later enabled one
            // at every hour of the day.
            schedule(id = 1L, petId = 1L, timeOfDay = LocalTime.of(7, 0), enabled = false),
            schedule(id = 2L, petId = 1L, timeOfDay = LocalTime.of(18, 10)),
        )

        val row = viewModel.uiState.value.rows.single()
        assertEquals(LocalTime.of(18, 10), row.nextFeedAt!!.toLocalTime())
    }

    @Test
    fun `pet without schedules has no next feed and rows keep tint order`() {
        petRepository.seed(
            Pet(id = 1L, name = "Bella", photoUri = null, notes = null),
            Pet(id = 2L, name = "Max", photoUri = null, notes = null),
        )

        val rows = viewModel.uiState.value.rows
        assertEquals(listOf("Bella", "Max"), rows.map { it.pet.name })
        assertTrue(rows.all { it.nextFeedAt == null })
        assertEquals(listOf(0, 1), rows.map { it.tintIndex })
    }

    // ---------- add ----------

    @Test
    fun `save adds a trimmed pet and closes the sheet`() {
        viewModel.openAddSheet()
        assertTrue(viewModel.uiState.value.sheet!!.isNew)

        viewModel.updateSheetName("  Milo  ")
        viewModel.updateSheetNotes(" Beagle · 2 yrs ")
        viewModel.saveSheet()

        val saved = viewModel.uiState.value.rows.single().pet
        assertEquals("Milo", saved.name)
        assertEquals("Beagle · 2 yrs", saved.notes)
        assertNull(viewModel.uiState.value.sheet)
    }

    @Test
    fun `blank name keeps the sheet open and saves nothing`() {
        viewModel.openAddSheet()
        viewModel.updateSheetName("   ")
        viewModel.saveSheet()

        assertTrue(viewModel.uiState.value.rows.isEmpty())
        assertNotNull(viewModel.uiState.value.sheet)
    }

    // ---------- edit ----------

    @Test
    fun `edit prefills from the pet and updates in place`() {
        seedBella()
        viewModel.openEditSheet(petId = 1L)

        val sheet = viewModel.uiState.value.sheet!!
        assertFalse(sheet.isNew)
        assertEquals("Bella", sheet.name)
        assertEquals("Golden Retriever · 3 yrs", sheet.notes)

        viewModel.updateSheetName("Bella Cooper")
        viewModel.saveSheet()

        val rows = viewModel.uiState.value.rows
        assertEquals(1, rows.size)
        assertEquals("Bella Cooper", rows.single().pet.name)
        assertEquals(1L, rows.single().pet.id)
    }

    // ---------- photo flow ----------

    @Test
    fun `picking a photo stores it and replacing deletes the old file on save`() {
        seedBella(photoUri = "file:///data/user/0/app/files/pet_photos/old.jpg")
        photoStore.nextResult = "file:///data/user/0/app/files/pet_photos/new.jpg"

        viewModel.openEditSheet(petId = 1L)
        viewModel.onPhotoPicked(Uri.parse("content://pick/1"))
        assertEquals("file:///data/user/0/app/files/pet_photos/new.jpg",
            viewModel.uiState.value.sheet!!.photoUri)

        viewModel.saveSheet()

        assertEquals("file:///data/user/0/app/files/pet_photos/new.jpg",
            viewModel.uiState.value.rows.single().pet.photoUri)
        // The replaced file is cleaned up; nothing else is touched.
        assertEquals(
            listOf("file:///data/user/0/app/files/pet_photos/old.jpg"),
            photoStore.deletions,
        )
    }

    @Test
    fun `picking twice in one session discards the first pick`() {
        seedBella()
        photoStore.nextResult = "file:///pick-1.jpg"
        viewModel.openEditSheet(petId = 1L)
        viewModel.onPhotoPicked(Uri.parse("content://pick/1"))

        photoStore.nextResult = "file:///pick-2.jpg"
        viewModel.onPhotoPicked(Uri.parse("content://pick/2"))

        assertEquals("file:///pick-2.jpg", viewModel.uiState.value.sheet!!.photoUri)
        assertEquals(listOf("file:///pick-1.jpg"), photoStore.deletions)
    }

    @Test
    fun `dismissing after a pick deletes the unsaved photo and keeps the pet`() {
        seedBella(photoUri = "file:///stored.jpg")
        photoStore.nextResult = "file:///unsaved.jpg"
        viewModel.openEditSheet(petId = 1L)
        viewModel.onPhotoPicked(Uri.parse("content://pick/1"))

        viewModel.dismissSheet()

        assertNull(viewModel.uiState.value.sheet)
        assertEquals(listOf("file:///unsaved.jpg"), photoStore.deletions)
        assertEquals("file:///stored.jpg", viewModel.uiState.value.rows.single().pet.photoUri)
    }

    @Test
    fun `removing the photo then cancelling keeps the stored file`() {
        seedBella(photoUri = "file:///stored.jpg")
        viewModel.openEditSheet(petId = 1L)

        viewModel.removeSheetPhoto()
        assertNull(viewModel.uiState.value.sheet!!.photoUri)
        assertTrue(photoStore.deletions.isEmpty())

        viewModel.dismissSheet()
        assertTrue(photoStore.deletions.isEmpty())
        assertEquals("file:///stored.jpg", viewModel.uiState.value.rows.single().pet.photoUri)
    }

    @Test
    fun `removing the photo then saving clears it and deletes the stored file`() {
        seedBella(photoUri = "file:///stored.jpg")
        viewModel.openEditSheet(petId = 1L)
        viewModel.removeSheetPhoto()

        viewModel.saveSheet()

        assertNull(viewModel.uiState.value.rows.single().pet.photoUri)
        assertEquals(listOf("file:///stored.jpg"), photoStore.deletions)
    }

    // ---------- delete ----------

    @Test
    fun `confirm deletes the pet and its photo file`() {
        seedBella(photoUri = "file:///stored.jpg")
        val bella = viewModel.uiState.value.rows.single().pet

        viewModel.requestDelete(bella)
        assertEquals(bella, viewModel.uiState.value.pendingDelete)

        viewModel.confirmDelete()

        assertTrue(viewModel.uiState.value.rows.isEmpty())
        assertNull(viewModel.uiState.value.pendingDelete)
        assertEquals(listOf("file:///stored.jpg"), photoStore.deletions)
    }

    @Test
    fun `cancel keeps the pet`() {
        seedBella()
        viewModel.requestDelete(viewModel.uiState.value.rows.single().pet)
        viewModel.cancelDelete()

        assertNull(viewModel.uiState.value.pendingDelete)
        assertEquals(1, viewModel.uiState.value.rows.size)
        assertTrue(photoStore.deletions.isEmpty())
    }

    @Test
    fun `deleting the pet open in the sheet closes the sheet`() {
        seedBella()
        viewModel.openEditSheet(petId = 1L)
        viewModel.requestDelete(viewModel.uiState.value.rows.single().pet)

        viewModel.confirmDelete()

        assertNull(viewModel.uiState.value.sheet)
        assertTrue(viewModel.uiState.value.rows.isEmpty())
    }

    /** Records persist results and every deleteIfOwned argument. */
    private class FakePetPhotoStore : PetPhotoStore {
        val persistCalls = mutableListOf<Uri>()
        val deletions = mutableListOf<String?>()
        var nextResult: String? = null

        override suspend fun persist(source: Uri): String? {
            persistCalls += source
            return nextResult
        }

        override fun deleteIfOwned(uriString: String?) {
            deletions += uriString
        }
    }
}
