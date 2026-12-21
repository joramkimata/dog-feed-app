package com.example.dogfeed.ui.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Placeholder detail destinations proving route arguments and back-navigation
 * work. The log sheet becomes a modal bottom sheet in Phase 3; the editors
 * become real forms in Phase 3.
 */

@Composable
fun ScheduleEditorPlaceholderScreen(scheduleId: Long?, onBack: () -> Unit) {
    DetailPlaceholderScaffold(
        title = scheduleId?.let { "Edit feeding #$it" } ?: "New feeding",
        onBack = onBack,
    ) {
        PlaceholderBody(
            "Schedule editor placeholder.\n" +
                "scheduleId = ${scheduleId ?: "null (new feeding)"}",
        )
    }
}

@Composable
fun PetEditorPlaceholderScreen(petId: Long?, onBack: () -> Unit) {
    DetailPlaceholderScaffold(
        title = petId?.let { "Edit pet #$it" } ?: "New pet",
        onBack = onBack,
    ) {
        PlaceholderBody(
            "Pet editor placeholder.\n" +
                "petId = ${petId ?: "null (new pet)"}",
        )
    }
}

@Composable
fun LogSheetPlaceholderScreen(onBack: () -> Unit) {
    DetailPlaceholderScaffold(title = "Log feeding", onBack = onBack) {
        PlaceholderBody("Log sheet placeholder.\nBecomes a modal bottom sheet in Phase 3.")
    }
}

@Composable
private fun DetailPlaceholderScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
private fun PlaceholderBody(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}
