package tz.co.izwebgroup.dogfeed.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek

/**
 * Single-letter day toggle from the schedule editor mockup: fully rounded,
 * selected = secondaryContainer fill with bold label. The visual pill keeps
 * the mockup's proportions, but the clickable area is padded out to the 48dp
 * minimum touch target, and TalkBack announces the full day name plus the
 * selection state instead of the bare letter.
 */
@Composable
fun DayChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(percent = 50)
    val description = contentDescription ?: label
    // Outer box = transparent 48dp touch target; inner pill keeps the
    // mockup's compact look (fill, border, rounding) at its natural size.
    Box(
        modifier = modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                this.contentDescription = description
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(min = 40.dp)
                .heightIn(min = 30.dp)
                .clip(shape)
                .background(if (selected) scheme.secondaryContainer else Color.Transparent)
                .border(
                    width = 1.dp,
                    color = if (selected) Color.Transparent else scheme.outlineVariant,
                    shape = shape,
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
            )
        }
    }
}

private val dayLetters = mapOf(
    DayOfWeek.MONDAY to "M",
    DayOfWeek.TUESDAY to "T",
    DayOfWeek.WEDNESDAY to "W",
    DayOfWeek.THURSDAY to "T",
    DayOfWeek.FRIDAY to "F",
    DayOfWeek.SATURDAY to "S",
    DayOfWeek.SUNDAY to "S",
)

/** Row of [DayChip]s, Monday first, like the mockup. */
@Composable
fun DayChipRow(
    selectedDays: Set<DayOfWeek>,
    onToggle: (DayOfWeek) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Zero gap in the Row: each chip's transparent box already carries the
    // 48dp touch target, and the visual gap between pills is preserved by
    // centering the compact pill inside it. 7 × 48dp = 336dp overflows
    // narrow screens, so the row scrolls horizontally as a safety valve.
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        DayOfWeek.entries.forEach { day ->
            DayChip(
                label = dayLetters.getValue(day),
                selected = day in selectedDays,
                onClick = { onToggle(day) },
                // Two days share each letter (T, S), so announce the full
                // day name rather than the bare glyph.
                contentDescription = day.name.lowercase()
                    .replaceFirstChar { it.uppercase() },
            )
        }
    }
}

/**
 * Single-select filter chips (History screen: All / This week / per pet).
 * M3 [FilterChip]'s selected container is already secondaryContainer,
 * matching the mockups; scrolls horizontally when the list overflows.
 */
@Composable
fun FilterChipRow(
    options: List<String>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, option ->
            FilterChip(
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                label = { Text(option) },
                // M3 chips render at 32dp; pad the touch target to 48dp.
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .padding(vertical = 2.dp),
            )
        }
    }
}
