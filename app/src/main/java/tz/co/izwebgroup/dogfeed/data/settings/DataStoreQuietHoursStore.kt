package tz.co.izwebgroup.dogfeed.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import tz.co.izwebgroup.dogfeed.domain.QuietHours
import tz.co.izwebgroup.dogfeed.domain.QuietHoursStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dogfeed_settings",
)

/**
 * DataStore-backed [QuietHoursStore]. Times are stored as seconds since
 * midnight — the same timezone-free convention
 * [tz.co.izwebgroup.dogfeed.data.local.DogFeedConverters] uses for feeding times.
 */
@Singleton
class DataStoreQuietHoursStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : QuietHoursStore {

    override fun observe(): Flow<QuietHours> =
        context.settingsDataStore.data.map { prefs ->
            QuietHours(
                enabled = prefs[Enabled] ?: false,
                start = prefs[StartSeconds]?.let { LocalTime.ofSecondOfDay(it.toLong()) }
                    ?: QuietHours.DEFAULT.start,
                end = prefs[EndSeconds]?.let { LocalTime.ofSecondOfDay(it.toLong()) }
                    ?: QuietHours.DEFAULT.end,
            )
        }

    override suspend fun set(quietHours: QuietHours) {
        context.settingsDataStore.edit { prefs ->
            prefs[Enabled] = quietHours.enabled
            prefs[StartSeconds] = quietHours.start.toSecondOfDay()
            prefs[EndSeconds] = quietHours.end.toSecondOfDay()
        }
    }

    private companion object {
        val Enabled = booleanPreferencesKey("quiet_hours_enabled")
        val StartSeconds = intPreferencesKey("quiet_hours_start_seconds")
        val EndSeconds = intPreferencesKey("quiet_hours_end_seconds")
    }
}
