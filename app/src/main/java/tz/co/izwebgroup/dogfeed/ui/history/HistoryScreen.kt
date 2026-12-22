package tz.co.izwebgroup.dogfeed.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedNavScaffold
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedTab
import tz.co.izwebgroup.dogfeed.ui.components.EmptyState
import tz.co.izwebgroup.dogfeed.ui.components.ErrorState
import tz.co.izwebgroup.dogfeed.ui.components.FilterChipRow
import tz.co.izwebgroup.dogfeed.ui.components.SectionCard
import tz.co.izwebgroup.dogfeed.ui.motion.RowEntranceTracker
import tz.co.izwebgroup.dogfeed.ui.motion.dogFeedRiseEntrance
import tz.co.izwebgroup.dogfeed.ui.motion.dogFeedRowEntrance
import tz.co.izwebgroup.dogfeed.ui.motion.rememberCountUp
import java.time.LocalDate

/**
 * History screen (mockup 03_history.png): filter chips, a "THIS WEEK" summary
 * card with the on-time ratio and a 7-bucket mini bar chart, then the feeding
 * log grouped by day (Today / Yesterday / date) with one card per row.
 */
@Composable
fun HistoryScreen(
    onTabSelected: (DogFeedTab) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val chips by viewModel.chips.collectAsState(initial = emptyList())
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val lookup by viewModel.lookup.collectAsState(initial = HistoryLookup())
    val summary by viewModel.weeklySummary.collectAsState(initial = null)
    val pagingItems = viewModel.pagedHistory.collectAsLazyPagingItems()
    val today = remember { LocalDate.now() }

    DogFeedNavScaffold(
        currentTab = DogFeedTab.HISTORY,
        onTabSelected = onTabSelected,
        title = "History",
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            FilterChipRow(
                options = chips.map { it.label },
                selectedIndex = chips.indexOfFirst { it.filter == selectedFilter }
                    .takeIf { it >= 0 },
                onSelect = { index -> chips.getOrNull(index)?.let(viewModel::onFilterSelected) },
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
            summary?.let { weekly ->
                WeeklySummaryCard(
                    summary = weekly,
                    modifier = Modifier
                        .dogFeedRiseEntrance()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            HistoryList(
                pagingItems = pagingItems,
                lookup = lookup,
                today = today,
                selectedFilter = selectedFilter,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun HistoryList(
    pagingItems: LazyPagingItems<FeedingLog>,
    lookup: HistoryLookup,
    today: LocalDate,
    selectedFilter: HistoryFilter,
    modifier: Modifier = Modifier,
) {
    val refreshError = (pagingItems.loadState.refresh as? LoadState.Error)?.error
    if (refreshError != null) {
        ErrorState(
            title = "Couldn't load history",
            message = refreshError.message ?: "Unknown error",
            onRetry = { pagingItems.retry() },
            modifier = modifier,
        )
        return
    }

    val logs = remember(pagingItems.itemCount) {
        (0 until pagingItems.itemCount).mapNotNull { pagingItems[it] }
    }
    // Staggered entrances (TASK-20): each row plays once per log id, so
    // scrolling back never replays a row but newly logged feedings animate in.
    val rowTracker = remember { RowEntranceTracker() }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (logs.isEmpty()) {
            if (pagingItems.loadState.refresh is LoadState.Loading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillParentMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                item {
                    EmptyState(
                        title = "No feedings",
                        message = emptyMessage(selectedFilter),
                    )
                }
            }
        } else {
            var rowIndex = 0
            HistoryGrouper.group(logs, today).forEach { group ->
                item { HistoryGroupHeader(group.label) }
                itemsIndexed(
                    items = group.rows,
                    key = { _, log -> "row-${log.id}" },
                ) { _, log ->
                    HistoryLogRow(
                        row = HistoryRows.build(log, lookup),
                        modifier = Modifier.dogFeedRowEntrance(
                            tracker = rowTracker,
                            key = "row-${log.id}",
                            index = rowIndex,
                        ),
                    )
                    rowIndex++
                }
            }
        }
    }
}

private fun emptyMessage(filter: HistoryFilter): String = when (filter) {
    HistoryFilter.All -> "Feedings you log will show up here."
    HistoryFilter.ThisWeek -> "Nothing logged this week yet."
    is HistoryFilter.ForPet -> "No feedings logged for this pet yet."
}

@Composable
private fun HistoryGroupHeader(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 6.dp),
    )
}

@Composable
private fun HistoryLogRow(
    row: HistoryRowModel,
    modifier: Modifier = Modifier,
) {
    SectionCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(
                    text = row.time,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.width(16.dp))
            Text(
                text = row.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .align(Alignment.Bottom),
            )
            Spacer(Modifier.width(8.dp))
            HistoryStatusPill(row.status)
        }
    }
}

@Composable
private fun WeeklySummaryCard(summary: WeeklySummary, modifier: Modifier = Modifier) {
    SectionCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        showBorder = false,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "THIS WEEK",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(2.dp))
                if (summary.decided > 0) {
                    // On-time count counts up when the screen appears (TASK-20).
                    val animatedOnTime = rememberCountUp(summary.onTime)
                    Text(
                        text = "$animatedOnTime / ${summary.decided} feeds on time",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (summary.perPet.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = summary.perPet
                                .joinToString("  ·  ") { "${it.petName} ${it.onTime}/${it.decided}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    Text(
                        text = "No feedings logged yet this week",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            WeeklyBarChart(
                buckets = summary.dailyBuckets,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

/**
 * Mini bar chart from the mockup: one rounded bar per day of the week
 * (Monday first), height proportional to that day's decided-feedings count.
 * Empty days get a faint stub so the seven-bucket rhythm stays visible.
 */
@Composable
private fun WeeklyBarChart(buckets: List<Int>, modifier: Modifier = Modifier) {
    val max = buckets.maxOrNull() ?: 0
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        buckets.forEach { count ->
            val height = when {
                count <= 0 -> 2.dp
                max <= 0 -> 4.dp
                else -> (28.dp * (count.toFloat() / max)).coerceAtLeast(4.dp)
            }
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(height)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (count <= 0) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    ),
            )
        }
    }
}
