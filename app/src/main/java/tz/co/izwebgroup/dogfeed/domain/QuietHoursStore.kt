package tz.co.izwebgroup.dogfeed.domain

import kotlinx.coroutines.flow.Flow

/**
 * Persistence seam for the [QuietHours] setting (T3.5). Implemented by
 * DataStoreQuietHoursStore and bound in di/SettingsModule: the alarm engine
 * and the reconcile use case read it, the Settings screen writes it.
 */
interface QuietHoursStore {
    /** Emits the current setting, and again on every change. */
    fun observe(): Flow<QuietHours>

    suspend fun set(quietHours: QuietHours)
}
