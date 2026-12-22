package tz.co.izwebgroup.dogfeed.ui.pets

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedNavScaffold
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedTab
import tz.co.izwebgroup.dogfeed.ui.components.EmptyState
import tz.co.izwebgroup.dogfeed.ui.components.PawIcon
import tz.co.izwebgroup.dogfeed.ui.motion.dogFeedDialogEntrance
import tz.co.izwebgroup.dogfeed.ui.motion.dogFeedSheetEntrance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The Pets tab (mockup 04): pet cards, the "add a pet" card, the
 * add/edit sheet and the delete confirmation. */
@Composable
fun PetsScreen(
    onTabSelected: (DogFeedTab) -> Unit,
    viewModel: PetsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    // System photo picker: no storage permission needed, but the picked Uri
    // is only readable during this session — which is why the ViewModel
    // copies it into app-private storage via PetPhotoStore.
    val pickPhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> uri?.let(viewModel::onPhotoPicked) }

    DogFeedNavScaffold(
        currentTab = DogFeedTab.PETS,
        onTabSelected = onTabSelected,
        title = "Pets",
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            when {
                !uiState.loaded -> Unit // first emission lands immediately
                uiState.rows.isEmpty() -> EmptyState(
                    title = "No pets yet",
                    message = "Add your first dog to start tracking feedings.",
                    actionLabel = "Add a pet",
                    onAction = viewModel::openAddSheet,
                )

                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(uiState.rows, key = { it.pet.id }) { row ->
                        PetCard(
                            row = row,
                            onClick = { viewModel.openEditSheet(row.pet.id) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item(key = "add-pet") {
                        AddPetCard(onClick = viewModel::openAddSheet)
                    }
                }
            }
        }
    }

    uiState.sheet?.let { sheet ->
        PetEditSheet(
            sheet = sheet,
            onNameChange = viewModel::updateSheetName,
            onNotesChange = viewModel::updateSheetNotes,
            onPickPhoto = {
                pickPhoto.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onRemovePhoto = viewModel::removeSheetPhoto,
            onSave = viewModel::saveSheet,
            onDismiss = viewModel::dismissSheet,
            onRequestDelete = viewModel::requestDelete,
            // The sheet only offers "Remove pet" for a pet that still exists.
            resolvePet = { petId -> uiState.rows.firstOrNull { it.pet.id == petId }?.pet },
        )
    }

    uiState.pendingDelete?.let { pet ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text("Remove ${pet.name}?", modifier = Modifier.dogFeedDialogEntrance()) },
            text = {
                Text(
                    "This also removes ${pet.name}'s feeding schedules and " +
                        "history. This can't be undone.",
                    modifier = Modifier.dogFeedDialogEntrance(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmDelete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDelete) { Text("Cancel") }
            },
        )
    }
}

/** Avatar tints from the mockup palette: the first card uses
 * primaryContainer, the next secondaryContainer, then tertiary. */
@Composable
private fun avatarTint(index: Int): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when (index % 3) {
        0 -> colors.primaryContainer to colors.onPrimaryContainer
        1 -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
}

@Composable
private fun PetCard(
    row: PetsViewModel.PetRow,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (container, content) = avatarTint(row.tintIndex)
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Minimum, not fixed: the name/notes/next-feed column grows
                // at large font scales and must not clip.
                .heightIn(min = 76.dp)
                .padding(horizontal = 16.dp)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PetAvatar(
                photoUri = row.pet.photoUri,
                initial = row.pet.name.trim().firstOrNull(),
                containerColor = container,
                contentColor = content,
                modifier = Modifier.size(56.dp),
                contentDescription = "Photo of ${row.pet.name}",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = row.pet.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!row.pet.notes.isNullOrBlank()) {
                    Text(
                        text = row.pet.notes!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = row.nextFeedAt
                        ?.let { "Next feed ${formatFeedTime(it)}" }
                        ?: "No feeding schedule",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (row.nextFeedAt != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
            }
            // Chevron on the card's right edge (mockup 04).
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Edit ${row.pet.name}",
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

/** The mockup's dashed "Add a pet" card: plus-avatar, title, subtitle. */
@Composable
private fun AddPetCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .dashedBorder(
                color = MaterialTheme.colorScheme.outline,
                cornerRadius = 20.dp,
                strokeWidth = 1.6.dp,
            ),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(modifier = Modifier.padding(start = 14.dp)) {
                Text(
                    text = "Add a pet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Name, breed, photo and feeding prefs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Round avatar: the pet's photo when it has one, otherwise the mockup's
 * colored circle with a bold initial (or a paw when there's no name yet).
 * Pass a [contentDescription] (e.g. the pet's name) for the photo case so
 * TalkBack announces which dog the picture shows; the initial/paw fallbacks
 * are self-describing and stay decorative. */
@Composable
fun PetAvatar(
    photoUri: String?,
    initial: Char?,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val photo = rememberPetPhoto(photoUri)
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
    ) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                if (initial != null) {
                    Text(
                        text = initial.uppercaseChar().toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                    )
                } else {
                    PawIcon(
                        modifier = Modifier.size(28.dp),
                        tint = contentColor,
                        contentDescription = null,
                    )
                }
            }
        }
    }
}

/** Decodes a stored photo off the main thread; null while loading or when
 * the file is gone (the card then falls back to the initial avatar). */
@Composable
private fun rememberPetPhoto(photoUri: String?): ImageBitmap? {
    if (photoUri.isNullOrBlank()) return null
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, photoUri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(photoUri))
                    ?.use { stream -> BitmapFactory.decodeStream(stream)?.asImageBitmap() }
            }.getOrNull()
        }
    }.value
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PetEditSheet(
    sheet: PetsViewModel.PetSheet,
    onNameChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onRequestDelete: (Pet) -> Unit,
    resolvePet: (Long) -> Pet?,
) {
    val (container, content) = avatarTint(0)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Scrollable so the sheet never clips at large font scales.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                // Content lifts behind the sheet's own slide-in (TASK-20).
                .dogFeedSheetEntrance(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PetAvatar(
                    photoUri = sheet.photoUri,
                    initial = sheet.name.trim().firstOrNull(),
                    containerColor = container,
                    contentColor = content,
                    modifier = Modifier.size(72.dp),
                    contentDescription = "Photo of ${sheet.name.ifBlank { "new pet" }}",
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = onPickPhoto) {
                        Text(if (sheet.photoUri != null) "Change photo" else "Add photo")
                    }
                    if (sheet.photoUri != null) {
                        TextButton(onClick = onRemovePhoto) {
                            Text(
                                "Remove photo",
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = sheet.name,
                onValueChange = onNameChange,
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = sheet.notes,
                onValueChange = onNotesChange,
                label = { Text("Breed · age · weight") },
                placeholder = { Text("Golden Retriever · 3 yrs · 28 kg") },
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = onSave,
                enabled = sheet.name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (sheet.isNew) "Add pet" else "Save changes")
            }

            if (!sheet.isNew) {
                val pet = sheet.petId?.let(resolvePet)
                if (pet != null) {
                    TextButton(
                        onClick = { onRequestDelete(pet) },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) { Text("Remove pet") }
                }
            }
        }
    }
}

/** Mockup clocks read "6:30 PM". */
private fun formatFeedTime(dateTime: LocalDateTime): String =
    dateTime.format(FEED_TIME_FORMAT)

private val FEED_TIME_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h:mm a", Locale.US)

/** The mockup's dashed outline around the "add a pet" card. */
private fun Modifier.dashedBorder(
    color: Color,
    cornerRadius: Dp,
    strokeWidth: Dp,
): Modifier = drawWithCache {
    val path = Path().apply {
        addRoundRect(
            RoundRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = size.height,
                cornerRadius = CornerRadius(cornerRadius.toPx()),
            ),
        )
    }
    onDrawWithContent {
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = strokeWidth.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f),
            ),
        )
        drawContent()
    }
}
