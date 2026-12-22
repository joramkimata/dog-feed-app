package com.example.dogfeed.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.dogfeed.data.notifications.FeedingNotifier
import com.example.dogfeed.domain.QuietHours
import com.example.dogfeed.domain.QuietHoursStore
import com.example.dogfeed.domain.ReminderScheduler
import com.example.dogfeed.permissions.AndroidReminderPermissionChecker
import com.example.dogfeed.permissions.PermissionSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject

/**
 * Backs the Settings screen (T3.5): live reminder-permission status, the
 * quiet-hours setting, and the test-notification button.
 *
 * Quiet-hours edits are persisted and then [ReminderScheduler.rescheduleAll]
 * re-arms every alarm against the new window, so the setting takes effect
 * immediately instead of at the next app start. Permission status is
 * re-read on every resume, like [com.example.dogfeed.ui.permissions.ReminderPermissionsViewModel]
 * — the real toggles live in system Settings.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val permissionChecker: AndroidReminderPermissionChecker,
    private val quietHoursStore: QuietHoursStore,
    private val reminderScheduler: ReminderScheduler,
    private val feedingNotifier: FeedingNotifier,
) : ViewModel() {

    private val _permissionSnapshot = MutableStateFlow(permissionChecker.snapshot())
    val permissionSnapshot: StateFlow<PermissionSnapshot> = _permissionSnapshot.asStateFlow()

    val quietHours: StateFlow<QuietHours> = quietHoursStore.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuietHours.DEFAULT)

    /** Result of the last test post; null until one is sent. */
    private val _testNotificationSent = MutableStateFlow<Boolean?>(null)
    val testNotificationSent: StateFlow<Boolean?> = _testNotificationSent.asStateFlow()

    fun refreshPermissions() {
        _permissionSnapshot.value = permissionChecker.snapshot()
    }

    fun setQuietHoursEnabled(enabled: Boolean) = updateQuietHours { it.copy(enabled = enabled) }

    fun setQuietHoursStart(start: LocalTime) = updateQuietHours { it.copy(start = start) }

    fun setQuietHoursEnd(end: LocalTime) = updateQuietHours { it.copy(end = end) }

    private fun updateQuietHours(transform: (QuietHours) -> QuietHours) {
        viewModelScope.launch {
            // Read through the store, not the collected state: the edit must
            // apply to the persisted value even if this flow was never collected.
            quietHoursStore.set(transform(quietHoursStore.observe().first()))
            reminderScheduler.rescheduleAll()
        }
    }

    /** Posts the test reminder; the state flow reports whether Android allowed it. */
    fun sendTestNotification() {
        _testNotificationSent.value = feedingNotifier.postTestNotification()
    }

    fun notificationSettingsIntent() = permissionChecker.notificationSettingsIntent()

    fun exactAlarmSettingsIntent() = permissionChecker.exactAlarmSettingsIntent()

    fun batteryOptimizationIntent() = permissionChecker.batteryOptimizationIntent()
}
