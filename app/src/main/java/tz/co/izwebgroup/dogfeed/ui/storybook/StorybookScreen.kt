package tz.co.izwebgroup.dogfeed.ui.storybook

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import tz.co.izwebgroup.dogfeed.ui.components.CountdownRing
import tz.co.izwebgroup.dogfeed.ui.components.DayChipRow
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedNavScaffold
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedTab
import tz.co.izwebgroup.dogfeed.ui.components.EmptyState
import tz.co.izwebgroup.dogfeed.ui.components.ErrorState
import tz.co.izwebgroup.dogfeed.ui.components.FilterChipRow
import tz.co.izwebgroup.dogfeed.ui.components.PawIcon
import tz.co.izwebgroup.dogfeed.ui.components.SectionCard
import tz.co.izwebgroup.dogfeed.ui.components.StatusPill
import tz.co.izwebgroup.dogfeed.ui.theme.FeedStatus
import tz.co.izwebgroup.dogfeed.ui.theme.LocalDogFeedStatusColors
import java.time.DayOfWeek

/**
 * Development "storybook" required by T0.2/T0.3: every theme token and shared
 * component rendered on one scrollable screen, framed by the real nav shell
 * so the scaffold, FAB and bottom-nav indicator are visible too. Strings are
 * hardcoded on purpose; this screen is replaced by the real screens in
 * Phase 3 and never ships as product UI.
 */
@Composable
fun StorybookScreen() {
    var selectedDays by remember {
        mutableStateOf(
            setOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
            ),
        )
    }
    var selectedFilter by remember { mutableStateOf(0) }

    DogFeedNavScaffold(
        currentTab = DogFeedTab.HOME,
        onTabSelected = { },
        title = "DogFeed",
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { },
                icon = { PawIcon() },
                text = { Text("Log fed") },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = innerPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "Phase 0 storybook — T0.2 theme tokens + T0.3 component library. " +
                        "Real screens replace this in Phase 3.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item { SectionHeader("Color tokens") }
            item { SwatchGrid() }

            item { SectionHeader("Typography (Roboto scale)") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Headline — Bella · Dinner", style = MaterialTheme.typography.headlineSmall)
                    Text("Title — Next feeding", style = MaterialTheme.typography.titleLarge)
                    Text("Body — 180 g · Dry food · Daily", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "LABEL — UPCOMING",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item { SectionHeader("Hero card + countdown ring") }
            item { HeroCardSample() }

            item { SectionHeader("Section cards") }
            item {
                SectionCard {
                    Text("07:30  Breakfast", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "180 g · Fed at 07:32",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { StreakCardSample() }

            item { SectionHeader("Status pills") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeedStatus.entries.forEach { status ->
                        StatusPill(status)
                    }
                }
            }

            item { SectionHeader("Day chips (multi-select)") }
            item {
                DayChipRow(
                    selectedDays = selectedDays,
                    onToggle = { day ->
                        selectedDays =
                            if (day in selectedDays) selectedDays - day else selectedDays + day
                    },
                )
            }

            item { SectionHeader("Filter chips (single-select)") }
            item {
                FilterChipRow(
                    options = listOf("All", "This week", "Bella", "Max"),
                    selectedIndex = selectedFilter,
                    onSelect = { selectedFilter = it },
                )
            }

            item { SectionHeader("Empty & error states") }
            item {
                EmptyState(
                    title = "No pets yet",
                    message = "Add your first dog to start tracking feedings.",
                    actionLabel = "Add a pet",
                )
            }
            item {
                ErrorState(
                    title = "Couldn't load history",
                    message = "Something went wrong while reading your feeding logs.",
                    onRetry = { },
                )
            }

            item { Spacer(Modifier.height(88.dp)) } // FAB clearance
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun HeroCardSample() {
    val scheme = MaterialTheme.colorScheme
    SectionCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = scheme.primary,
        showBorder = false,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "NEXT FEEDING",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primaryContainer,
                )
                Text(
                    "Bella · Dinner",
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onPrimary,
                )
                Text(
                    "in 2 h 15 min",
                    style = MaterialTheme.typography.headlineMedium,
                    color = scheme.onPrimary,
                )
                Text(
                    "180 g · Dry food · Daily",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.primaryContainer,
                )
            }
            // Mockup ring: 68dp, track #A98A4A, ~250° sweep, primaryContainer arc.
            CountdownRing(
                progress = 0.69f,
                modifier = Modifier.size(68.dp),
                trackColor = Color(0xFFA98A4A),
                progressColor = scheme.primaryContainer,
                content = {
                    PawIcon(
                        modifier = Modifier.size(26.dp),
                        tint = scheme.onPrimary,
                        contentDescription = null,
                    )
                },
            )
        }
    }
}

@Composable
private fun StreakCardSample() {
    val palette = LocalDogFeedStatusColors.current
    SectionCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = palette.fed.container,
        showBorder = false,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PawIcon(
                modifier = Modifier.size(24.dp),
                tint = palette.fed.content,
                contentDescription = null,
            )
            Column {
                Text(
                    "7-day streak!",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.fed.content,
                )
                Text(
                    "Bella has been fed on time every day this week",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.fed.content,
                )
            }
        }
    }
}

private fun Color.toHex(): String {
    fun channel(v: Float) = (v * 255f).roundToInt().coerceIn(0, 255)
    return "#%02X%02X%02X".format(channel(red), channel(green), channel(blue))
}

@Composable
private fun SwatchGrid() {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalDogFeedStatusColors.current
    val swatches = listOf(
        "primary" to scheme.primary,
        "primaryContainer" to scheme.primaryContainer,
        "secondaryContainer" to scheme.secondaryContainer,
        "surface" to scheme.surface,
        "surfaceVariant" to scheme.surfaceVariant,
        "outline" to scheme.outline,
        "error" to scheme.error,
        "fed" to palette.fed.container,
        "skipped/late" to palette.skipped.container,
        "upcoming" to palette.upcoming.container,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        swatches.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (name, color) ->
                    Swatch(name, color, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Swatch(name: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = color.toHex(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
