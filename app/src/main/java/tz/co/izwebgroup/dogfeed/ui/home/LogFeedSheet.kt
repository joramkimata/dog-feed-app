package tz.co.izwebgroup.dogfeed.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.notifications.ReminderTexts
import tz.co.izwebgroup.dogfeed.ui.components.FilterChipRow
import tz.co.izwebgroup.dogfeed.ui.motion.dogFeedSheetEntrance
import java.time.format.DateTimeFormatter

private val chipTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * "Log fed" bottom sheet (mockup 01 FAB): pet, meal, portion, status and note,
 * saved through [tz.co.izwebgroup.dogfeed.domain.usecase.LogFeed].
 *
 * Portion is shown but not editable: [tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog]
 * has no portion column of its own — a logged meal takes its portion from the
 * schedule it is tied to, and ad-hoc meals have none to store.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogFeedSheet(
    pets: List<Pet>,
    schedules: List<FeedingSchedule>,
    onDismiss: () -> Unit,
    onSave: (petId: Long, scheduleId: Long?, status: FeedingStatus, note: String?) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        var selectedPetIndex by remember { mutableIntStateOf(0) }
        val pet = pets.getOrNull(selectedPetIndex)
        val petSchedules = schedules
            .filter { it.enabled && it.petId == pet?.id }
            .sortedBy { it.timeOfDay }
        // Chips are the pet's meals plus a trailing "Ad-hoc (now)"; an index
        // past the last meal *is* the ad-hoc chip. Re-picking the pet resets.
        var mealIndex by remember(pet?.id) { mutableIntStateOf(0) }
        var status by remember { mutableStateOf(FeedingStatus.FED) }
        var note by remember { mutableStateOf("") }

        val selectedSchedule = petSchedules.getOrNull(mealIndex)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                // M3 slides the sheet itself in; the content lifts behind it
                // so the sheet feels layered (TASK-20 motion pass).
                .dogFeedSheetEntrance(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Log a feeding",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            SectionLabel("Pet")
            FilterChipRow(
                options = pets.map { it.name },
                selectedIndex = selectedPetIndex,
                onSelect = { selectedPetIndex = it },
            )

            SectionLabel("Meal")
            FilterChipRow(
                options = petSchedules.map {
                    "${ReminderTexts.mealLabel(it.timeOfDay)} ${it.timeOfDay.format(chipTimeFormatter)}"
                } + AD_HOC_LABEL,
                selectedIndex = mealIndex.coerceAtMost(petSchedules.size),
                onSelect = { mealIndex = it },
            )
            Text(
                text = selectedSchedule
                    ?.let {
                        "${it.portionGrams} g · ${HomeUiState.foodLabel(it.foodType)}"
                    }
                    ?: "Ad-hoc meal, logged at the current time",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionLabel("Status")
            FilterChipRow(
                options = listOf("Fed", "Skipped"),
                selectedIndex = if (status == FeedingStatus.FED) 0 else 1,
                onSelect = {
                    status = if (it == 0) FeedingStatus.FED else FeedingStatus.SKIPPED
                },
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3,
            )

            Button(
                onClick = {
                    pet?.let { currentPet ->
                        onSave(currentPet.id, selectedSchedule?.id, status, note)
                    }
                },
                enabled = pet != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save log")
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private const val AD_HOC_LABEL = "Ad-hoc (now)"
