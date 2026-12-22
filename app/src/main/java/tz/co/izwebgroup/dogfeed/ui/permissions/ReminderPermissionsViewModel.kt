package tz.co.izwebgroup.dogfeed.ui.permissions

import androidx.lifecycle.ViewModel
import tz.co.izwebgroup.dogfeed.permissions.AndroidReminderPermissionChecker
import tz.co.izwebgroup.dogfeed.permissions.PermissionSnapshot
import tz.co.izwebgroup.dogfeed.permissions.ReminderGate
import tz.co.izwebgroup.dogfeed.permissions.gate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * Holds the live permission snapshot for screens that show reminder status
 * (onboarding gate, Settings rows). Both re-check on resume, since the user
 * flips the real toggles in system Settings, not in this app.
 */
@HiltViewModel
class ReminderPermissionsViewModel @Inject constructor(
    private val checker: AndroidReminderPermissionChecker,
) : ViewModel() {

    private val _snapshot = MutableStateFlow(checker.snapshot())
    val snapshot: StateFlow<PermissionSnapshot> = _snapshot.asStateFlow()

    fun refresh() {
        _snapshot.value = checker.snapshot()
    }

    fun exactAlarmSettingsIntent() = checker.exactAlarmSettingsIntent()

    fun batteryOptimizationIntent() = checker.batteryOptimizationIntent()
}

/** Convenience for composables: snapshot plus the derived gate. */
data class ReminderGateState(
    val snapshot: PermissionSnapshot,
    val gate: ReminderGate,
) {
    companion object {
        fun of(snapshot: PermissionSnapshot) =
            ReminderGateState(snapshot, snapshot.gate())
    }
}
