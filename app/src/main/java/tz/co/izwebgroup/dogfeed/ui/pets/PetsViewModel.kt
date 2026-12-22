package tz.co.izwebgroup.dogfeed.ui.pets

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.repository.PetRepository
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.NextTriggerCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Backs the Pets screen (mockup 04): the pet cards with each pet's next
 * feeding, the add/edit sheet, and delete-with-confirm. Schedules and logs
 * are never touched here — deleting a pet cascades them at the database
 * level (T1.1 foreign keys); this ViewModel only cleans up the pet's photo
 * file through [PetPhotoStore].
 */
@HiltViewModel
class PetsViewModel @Inject constructor(
    private val petRepository: PetRepository,
    private val scheduleRepository: ScheduleRepository,
    private val photoStore: PetPhotoStore,
) : ViewModel() {

    /** One pet card: the pet row, its next feeding (null when none is due),
     * and a stable index the screen turns into an avatar tint. */
    data class PetRow(
        val pet: Pet,
        val nextFeedAt: LocalDateTime?,
        val tintIndex: Int,
    )

    /** The add/edit sheet. [petId] null means "new pet"; [originalPhotoUri]
     * is what the pet row stored before this editing session, so unsaved or
     * replaced photo files can be cleaned up. */
    data class PetSheet(
        val petId: Long?,
        val name: String = "",
        val notes: String = "",
        val photoUri: String? = null,
        val originalPhotoUri: String? = null,
    ) {
        val isNew: Boolean get() = petId == null
    }

    data class UiState(
        val rows: List<PetRow> = emptyList(),
        val loaded: Boolean = false,
        val sheet: PetSheet? = null,
        val pendingDelete: Pet? = null,
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                petRepository.observePets(),
                scheduleRepository.observeAllSchedules(),
            ) { pets, schedules ->
                val now = LocalDateTime.now()
                pets.mapIndexed { index, pet ->
                    PetRow(
                        pet = pet,
                        nextFeedAt = nextFeedFor(pet.id, schedules, now),
                        tintIndex = index,
                    )
                }
            }.collect { rows ->
                _uiState.update { it.copy(rows = rows, loaded = true) }
            }
        }
    }

    /** Earliest upcoming occurrence among the pet's enabled schedules, or
     * null when the pet has none. Uses the same DST-safe rule as the alarm
     * engine and the Home hero card ([NextTriggerCalculator]). */
    private fun nextFeedFor(
        petId: Long,
        schedules: List<FeedingSchedule>,
        now: LocalDateTime,
    ): LocalDateTime? = schedules
        .filter { it.petId == petId && it.enabled }
        .mapNotNull { NextTriggerCalculator.nextOccurrenceAfter(it, now) }
        .minOrNull()

    // ---------- add / edit sheet ----------

    fun openAddSheet() {
        _uiState.update { it.copy(sheet = PetSheet(petId = null)) }
    }

    fun openEditSheet(petId: Long) {
        viewModelScope.launch {
            val pet = petRepository.getPet(petId) ?: return@launch
            _uiState.update {
                it.copy(
                    sheet = PetSheet(
                        petId = pet.id,
                        name = pet.name,
                        notes = pet.notes.orEmpty(),
                        photoUri = pet.photoUri,
                        originalPhotoUri = pet.photoUri,
                    ),
                )
            }
        }
    }

    fun updateSheetName(name: String) = updateSheet { it.copy(name = name) }

    fun updateSheetNotes(notes: String) = updateSheet { it.copy(notes = notes) }

    private fun updateSheet(transform: (PetSheet) -> PetSheet) {
        _uiState.update { state ->
            state.sheet?.let { state.copy(sheet = transform(it)) } ?: state
        }
    }

    /** Copies a photo picked via the system picker into private storage and
     * shows it in the sheet. A photo picked earlier in the same session (and
     * never saved) is deleted right away. */
    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            val stored = photoStore.persist(uri) ?: return@launch
            val sheet = _uiState.value.sheet ?: return@launch
            deleteIfUnsavedPick(sheet)
            updateSheet { it.copy(photoUri = stored) }
        }
    }

    /** Clears the sheet photo. The pet's stored photo file survives until
     * save actually replaces it (cancel must not delete stored data). */
    fun removeSheetPhoto() {
        val sheet = _uiState.value.sheet ?: return
        val picked = sheet.photoUri ?: return
        if (picked != sheet.originalPhotoUri) photoStore.deleteIfOwned(picked)
        updateSheet { it.copy(photoUri = null) }
    }

    /** Closes the sheet; a picked-but-unsaved photo is discarded with it. */
    fun dismissSheet() {
        val sheet = _uiState.value.sheet ?: return
        deleteIfUnsavedPick(sheet)
        _uiState.update { it.copy(sheet = null) }
    }

    /** Inserts or updates through [PetRepository] (persisted by Room) and
     * removes the photo file this session replaced. */
    fun saveSheet() {
        val sheet = _uiState.value.sheet ?: return
        val name = sheet.name.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            petRepository.upsertPet(
                Pet(
                    id = sheet.petId ?: 0L,
                    name = name,
                    photoUri = sheet.photoUri,
                    notes = sheet.notes.trim().ifEmpty { null },
                ),
            )
            if (sheet.photoUri != sheet.originalPhotoUri) {
                photoStore.deleteIfOwned(sheet.originalPhotoUri)
            }
            _uiState.update { it.copy(sheet = null) }
        }
    }

    private fun deleteIfUnsavedPick(sheet: PetSheet) {
        sheet.photoUri
            ?.takeIf { it != sheet.originalPhotoUri }
            ?.let(photoStore::deleteIfOwned)
    }

    // ---------- delete with confirm ----------

    fun requestDelete(pet: Pet) {
        _uiState.update { it.copy(pendingDelete = pet) }
    }

    fun cancelDelete() {
        _uiState.update { it.copy(pendingDelete = null) }
    }

    /** Confirmed removal: the database cascades this pet's schedules and
     * logs; here we also delete its photo file and close a stale sheet. */
    fun confirmDelete() {
        val pet = _uiState.value.pendingDelete ?: return
        viewModelScope.launch {
            petRepository.deletePet(pet.id)
            photoStore.deleteIfOwned(pet.photoUri)
            _uiState.update {
                it.copy(
                    pendingDelete = null,
                    sheet = it.sheet?.takeIf { sheet -> sheet.petId != pet.id },
                )
            }
        }
    }
}
