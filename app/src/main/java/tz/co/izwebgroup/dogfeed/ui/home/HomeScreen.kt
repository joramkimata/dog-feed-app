package tz.co.izwebgroup.dogfeed.ui.home

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.domain.model.TimelineItem
import tz.co.izwebgroup.dogfeed.ui.components.CountdownRing
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedNavScaffold
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedTab
import tz.co.izwebgroup.dogfeed.ui.components.EmptyState
import tz.co.izwebgroup.dogfeed.ui.components.PawIcon
import tz.co.izwebgroup.dogfeed.ui.motion.CelebrationBurst
import tz.co.izwebgroup.dogfeed.ui.motion.RowEntranceTracker
import tz.co.izwebgroup.dogfeed.ui.motion.dogFeedDialogEntrance
import tz.co.izwebgroup.dogfeed.ui.motion.dogFeedRingPulse
import tz.co.izwebgroup.dogfeed.ui.motion.dogFeedRiseEntrance
import tz.co.izwebgroup.dogfeed.ui.motion.dogFeedRowEntrance
import tz.co.izwebgroup.dogfeed.ui.motion.rememberCelebrationBurst
import tz.co.izwebgroup.dogfeed.ui.motion.rememberCountUp
import tz.co.izwebgroup.dogfeed.ui.motion.rememberRingSweep
import tz.co.izwebgroup.dogfeed.ui.theme.LocalDogFeedHeroColors
import tz.co.izwebgroup.dogfeed.ui.theme.LocalDogFeedStatusColors

/**
 * Home dashboard (mockup 01): hero next-feeding card, today's timeline with
 * quick-log, streak card, and the "Log fed" extended FAB with its bottom
 * sheet. Rows and the sheet write through [HomeViewModel], whose Room-backed
 * flows refresh the screen the moment a log lands.
 */
@Composable
fun HomeScreen(
    onTabSelected: (DogFeedTab) -> Unit,
    onNewPet: () -> Unit,
    onNewSchedule: () -> Unit,
    onEditSchedule: (Long) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var sheetOpen by remember { mutableStateOf(false) }
    var quickLogItem by remember { mutableStateOf<TimelineItem?>(null) }
    // Motion layer (TASK-20): staggered row entrances + the feed-logged burst.
    val rowTracker = remember { RowEntranceTracker() }
    val celebration = rememberCelebrationBurst()

    DogFeedNavScaffold(
        currentTab = DogFeedTab.HOME,
        onTabSelected = onTabSelected,
        title = "DogFeed",
        topBarActions = {
            // The only entry point to the schedule editor on a populated
            // device; the empty state offers the same route as a card action.
            IconButton(onClick = onNewSchedule) {
                Icon(Icons.Filled.Add, contentDescription = "New feeding")
            }
            state.avatarInitial?.let { initial ->
                Surface(
                    modifier = Modifier
                        .padding(end = 16.dp)
                        .size(32.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            // Logging needs at least one pet to attach the meal to.
            if (state.pets.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { sheetOpen = true },
                    icon = { PawIcon(modifier = Modifier.size(20.dp), contentDescription = null) },
                    text = { Text("Log fed") },
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            if (state.isEmpty) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (state.pets.isEmpty()) {
                        EmptyState(
                            title = "No pets yet",
                            message = "Add your first dog to start getting feeding reminders.",
                            actionLabel = "Add a pet",
                            onAction = onNewPet,
                        )
                    } else {
                        EmptyState(
                            title = "No feeding schedule",
                            message = "${state.pets.first().name} has no mealtimes yet. " +
                                "Add a schedule to get reminders.",
                            actionLabel = "Add a schedule",
                            onAction = onNewSchedule,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "hero") {
                        // Tapping the hero edits the next feeding's schedule
                        // (T3.2's edit mode); the id rides the route argument.
                        val nextScheduleId = state.nextFeed?.schedule?.id
                        HeroCard(
                            state = state,
                            onEdit = nextScheduleId?.let { id -> { onEditSchedule(id) } },
                            modifier = Modifier.dogFeedRiseEntrance(),
                        )
                    }
                    item(key = "today-header") {
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(start = 8.dp, top = 8.dp)
                                .dogFeedRowEntrance(rowTracker, key = "today-header", index = 1),
                        )
                    }
                    itemsIndexed(
                        items = state.timeline,
                        key = { _, item ->
                            item.logId?.let { "log-$it" }
                                ?: "upcoming-${item.scheduleId}-${item.plannedAtMillis}"
                        },
                    ) { index, item ->
                        val rowKey = item.logId?.let { "log-$it" }
                            ?: "upcoming-${item.scheduleId}-${item.plannedAtMillis}"
                        TimelineRow(
                            item = item,
                            state = state,
                            onClick = { quickLogItem = item },
                            modifier = Modifier.dogFeedRowEntrance(rowTracker, key = rowKey, index = index + 2),
                        )
                    }
                    if (state.showStreak) {
                        item(key = "streak") {
                            StreakCard(state)
                        }
                    }
                }
            }

            quickLogItem?.let { item ->
                QuickLogDialog(
                    item = item,
                    state = state,
                    onFed = {
                        viewModel.quickLog(item, FeedingStatus.FED)
                        // A logged feeding earns the little burst (TASK-20).
                        celebration.trigger()
                        quickLogItem = null
                    },
                    onSkipped = {
                        viewModel.quickLog(item, FeedingStatus.SKIPPED)
                        quickLogItem = null
                    },
                    onDismiss = { quickLogItem = null },
                )
            }

            // Feed-logged celebration: last child so it draws above the list;
            // the Canvas never intercepts touches.
            CelebrationBurst(celebration, Modifier.matchParentSize())
        }

        if (sheetOpen && state.pets.isNotEmpty()) {
            LogFeedSheet(
                pets = state.pets,
                schedules = state.schedules,
                onDismiss = { sheetOpen = false },
                onSave = { petId, scheduleId, status, note ->
                    if (status == FeedingStatus.FED) celebration.trigger()
                    viewModel.logFed(petId, scheduleId, status, note)
                    sheetOpen = false
                },
            )
        }
    }
}

/** Tinted hero card (colors from LocalDogFeedHeroColors): next feeding,
 * countdown, portion line, progress ring. */
@Composable
private fun HeroCard(
    state: HomeUiState,
    onEdit: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val hero = LocalDogFeedHeroColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onEdit != null) Modifier.clickable(onClick = onEdit) else Modifier),
        shape = RoundedCornerShape(24.dp),
        color = hero.container,
        contentColor = hero.onContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "NEXT FEEDING",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = hero.secondaryText,
                )
                Text(
                    text = state.heroTitle.orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = hero.onContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state.countdownText,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = hero.onContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state.heroDetail.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = hero.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            CountdownRing(
                // Sweeps in from empty on screen entry, then eases with each
                // 15s countdown tick; pulses gently once feeding time is near.
                progress = rememberRingSweep(state.ringProgress),
                modifier = Modifier
                    .padding(start = 12.dp)
                    .size(68.dp)
                    .dogFeedRingPulse(state.feedingTimeNear),
                trackColor = hero.ringTrack,
                progressColor = hero.ringProgress,
                contentDescription = "Time until next feeding",
            )
        }
    }
}

/** One timeline row: time, meal, portion/outcome sub-line, status pill; tap to quick-log. */
@Composable
private fun TimelineRow(
    item: TimelineItem,
    state: HomeUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = scheme.outlineVariant,
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = scheme.surface,
    ) {
        Row(
            modifier = Modifier
                // Minimum, not fixed: at large font scales the two text
                // lines grow past 72dp and must not clip.
                .heightIn(min = 72.dp)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = HomeUiState.formatTime(item.plannedAtMillis),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row {
                    Text(
                        text = HomeUiState.rowTitle(item, state.multiPetToday),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = " · ",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Text(
                        text = HomeUiState.rowSubLine(
                            item,
                            item.logId?.let { state.actualAtByLogId[it] },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            TimelineStatusPill(
                status = item.status,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** Green streak card (mockup): paw, "7-day streak!", pet-specific subtitle. */
@Composable
private fun StreakCard(state: HomeUiState, modifier: Modifier = Modifier) {
    val fed = LocalDogFeedStatusColors.current.fed
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = fed.container,
        contentColor = fed.content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PawIcon(
                modifier = Modifier.size(24.dp),
                tint = fed.content,
                contentDescription = null,
            )
            Column {
                // Count-up on screen entry (TASK-20); same wording as
                // HomeUiState.streakTitle, which stays the tested source of truth.
                val animatedDays = rememberCountUp(state.streakDays)
                Text(
                    text = "$animatedDays-day streak!",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = fed.content,
                )
                Text(
                    text = state.streakSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = fed.content,
                )
            }
        }
    }
}

/** Row-tap dialog: log the feeding as Fed or Skipped (mockup quick-log). */
@Composable
private fun QuickLogDialog(
    item: TimelineItem,
    state: HomeUiState,
    onFed: () -> Unit,
    onSkipped: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "${HomeUiState.rowTitle(item, state.multiPetToday)} · " +
                    HomeUiState.formatTime(item.plannedAtMillis),
                modifier = Modifier.dogFeedDialogEntrance(),
            )
        },
        text = {
            Text(
                "Log this feeding as",
                modifier = Modifier.dogFeedDialogEntrance(),
            )
        },
        confirmButton = {
            TextButton(onClick = onFed) { Text("Fed") }
        },
        dismissButton = {
            TextButton(onClick = onSkipped) { Text("Skipped") }
        },
    )
}
