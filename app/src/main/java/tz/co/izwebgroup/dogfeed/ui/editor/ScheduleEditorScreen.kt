package tz.co.izwebgroup.dogfeed.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.ui.components.DayChipRow
import tz.co.izwebgroup.dogfeed.ui.components.FilterChipRow
import tz.co.izwebgroup.dogfeed.ui.components.PawIcon
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Mockup 02_new_feeding labels for the food-type chips. */
private val FoodType.chipLabel: String
    get() = when (this) {
        FoodType.DRY -> "Dry"
        FoodType.WET -> "Wet"
        FoodType.RAW -> "Raw"
        FoodType.TREATS -> "Treats"
    }

private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm", Locale.US)
private val meridiemFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("a", Locale.US)

/**
 * Schedule editor (T3.2), mapping 1:1 to mockup 02_new_feeding: large feed
 * time (tap opens the M3 time picker), day chips, portion stepper, food-type
 * chips, pet dropdown, notes, and the full-width Save button.
 *
 * Reached from the `scheduleEditor` / `scheduleEditor/{scheduleId}` routes;
 * the route argument feeds the ViewModel's SavedStateHandle, so no extra
 * wiring is needed here beyond [onBack].
 */
@Composable
fun ScheduleEditorScreen(onBack: () -> Unit) {
    val viewModel: ScheduleEditorViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    var showTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.saved.collect { onBack() }
    }

    ScheduleEditorContent(
        state = state,
        onBack = onBack,
        onRequestTimePicker = { showTimePicker = true },
        onTimeChanged = viewModel::onTimeChanged,
        onToggleDay = viewModel::toggleDay,
        onStepPortion = viewModel::stepPortion,
        onSelectFoodType = viewModel::selectFoodType,
        onSelectPet = viewModel::selectPet,
        onNotesChanged = viewModel::onNotesChanged,
        onSave = viewModel::save,
    )

    if (showTimePicker) {
        FeedTimePickerDialog(
            currentTime = state.timeOfDay,
            onDismiss = { showTimePicker = false },
            onConfirm = { hour, minute ->
                viewModel.onTimeChanged(LocalTime.of(hour, minute))
                showTimePicker = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditorContent(
    state: ScheduleEditorState,
    onBack: () -> Unit,
    onRequestTimePicker: () -> Unit,
    onTimeChanged: (LocalTime) -> Unit,
    onToggleDay: (DayOfWeek) -> Unit,
    onStepPortion: (Int) -> Unit,
    onSelectFoodType: (FoodType) -> Unit,
    onSelectPet: (Long) -> Unit,
    onNotesChanged: (String) -> Unit,
    onSave: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Scaffold(
        containerColor = scheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEdit) "Edit feeding" else "New feeding") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            // ---- Feed time (mockup: 6:30 PM + caption, divider under it) ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onRequestTimePicker)
                    .padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // FlowRow (not Row): at large font scales the display-size
                // time and the meridiem wrap instead of overflowing the
                // screen; at normal scale it stays a single centered line.
                FlowRow(
                    horizontalArrangement = Arrangement.Center,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = state.timeOfDay.format(timeFormat),
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = state.timeOfDay.format(meridiemFormat),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.primary,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                Text(
                    text = "Feed time",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(bottom = 20.dp),
                thickness = 1.dp,
                color = scheme.outlineVariant,
            )

            // ---- Repeat on ----
            SectionLabel("Repeat on")
            DayChipRow(
                selectedDays = state.repeatDays,
                onToggle = onToggleDay,
                modifier = Modifier.padding(top = 12.dp),
            )
            InlineError(if (state.showErrors) state.daysError else null)

            // ---- Portion ----
            SectionLabel("Portion", topPadding = 20.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .heightIn(min = 56.dp)
                    .border(1.dp, scheme.outline, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.portionGrams.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "grams",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                StepperButton(
                    glyph = StepperGlyph.MINUS,
                    description = "Decrease portion by 10 grams",
                    containerColor = scheme.surfaceVariant,
                    contentColor = scheme.onSurface,
                    enabled = state.portionGrams >= 10,
                    onClick = { onStepPortion(-10) },
                )
                Spacer(Modifier.width(6.dp))
                StepperButton(
                    glyph = StepperGlyph.PLUS,
                    description = "Increase portion by 10 grams",
                    containerColor = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    onClick = { onStepPortion(10) },
                )
            }
            InlineError(if (state.showErrors) state.portionError else null)

            // ---- Food type ----
            SectionLabel("Food type", topPadding = 20.dp)
            FilterChipRow(
                options = FoodType.entries.map { it.chipLabel },
                selectedIndex = state.foodType.ordinal,
                onSelect = { index -> onSelectFoodType(FoodType.entries[index]) },
                modifier = Modifier.padding(top = 12.dp),
            )

            // ---- For pet ----
            SectionLabel("For pet", topPadding = 20.dp)
            PetDropdown(
                pets = state.pets,
                selectedPetId = state.petId,
                onSelectPet = onSelectPet,
                modifier = Modifier.padding(top = 12.dp),
            )
            InlineError(if (state.showErrors) state.petError else null)

            // ---- Notes ----
            SectionLabel("Notes (optional)", topPadding = 20.dp)
            OutlinedTextField(
                value = state.notes,
                onValueChange = onNotesChanged,
                placeholder = {
                    Text("Soak kibble in warm water", color = scheme.onSurfaceVariant)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            )

            // ---- Save ----
            Button(
                onClick = onSave,
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp)
                    .heightIn(min = 56.dp),
            ) {
                Text(
                    text = "Save schedule",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedTimePickerDialog(
    currentTime: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
) {
    val pickerState = rememberTimePickerState(
        initialHour = currentTime.hour,
        initialMinute = currentTime.minute,
        is24Hour = false,
    )
    TimePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(pickerState.hour, pickerState.minute) }) {
                Text("Save")
            }
        },
        title = { Text("Feed time") },
    ) {
        TimePicker(state = pickerState)
    }
}

@Composable
private fun SectionLabel(text: String, topPadding: Dp = 0.dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = topPadding),
    )
}

@Composable
private fun InlineError(text: String?) {
    if (text != null) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp),
        )
    }
}

private enum class StepperGlyph { MINUS, PLUS }

/** The mockup draws the stepper glyphs as plain lines; do the same. */
@Composable
private fun StepperGlyphIcon(glyph: StepperGlyph, tint: Color) {
    if (glyph == StepperGlyph.MINUS) {
        Box(
            Modifier
                .size(width = 12.dp, height = 2.dp)
                .background(tint, RoundedCornerShape(1.dp)),
        )
    } else {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(12.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(tint, RoundedCornerShape(1.dp)),
            )
            Box(
                Modifier
                    .size(width = 2.dp, height = 12.dp)
                    .background(tint, RoundedCornerShape(1.dp)),
            )
        }
    }
}

/** Mockup stepper square: 30×30dp visual, 8dp corners, glyph centered,
 * inside a transparent 48dp touch target. */
@Composable
private fun StepperButton(
    glyph: StepperGlyph,
    description: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = containerColor,
            contentColor = contentColor,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .size(30.dp)
                .alpha(if (enabled) 1f else 0.38f),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                StepperGlyphIcon(glyph = glyph, tint = contentColor)
            }
        }
    }
}

/** "For pet" outlined field: paw avatar, pet name, dropdown chevron (mockup 02). */
@Composable
private fun PetDropdown(
    pets: List<Pet>,
    selectedPetId: Long?,
    onSelectPet: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    val selectedPet = pets.firstOrNull { it.id == selectedPetId }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .border(BorderStroke(1.dp, scheme.outline), RoundedCornerShape(14.dp))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = scheme.primaryContainer,
                shape = RoundedCornerShape(percent = 50),
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    PawIcon(
                        modifier = Modifier.size(18.dp),
                        tint = scheme.onPrimaryContainer,
                        contentDescription = null,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = selectedPet?.name ?: "Choose a pet",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selectedPet != null) FontWeight.Bold else FontWeight.Normal,
                color = if (selectedPet != null) scheme.onSurface else scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "Choose a pet",
                tint = scheme.onSurfaceVariant,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(),
        ) {
            pets.forEach { pet ->
                DropdownMenuItem(
                    text = { Text(pet.name) },
                    onClick = {
                        onSelectPet(pet.id)
                        expanded = false
                    },
                )
            }
        }
    }
}
