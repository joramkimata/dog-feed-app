package tz.co.izwebgroup.dogfeed.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [QuietHoursStore] for unit tests; records every write. */
class FakeQuietHoursStore(
    initial: QuietHours = QuietHours.DEFAULT,
) : QuietHoursStore {

    private val state = MutableStateFlow(initial)

    /** Every value passed to [set], in order. */
    val writes = mutableListOf<QuietHours>()

    override fun observe(): Flow<QuietHours> = state

    override suspend fun set(quietHours: QuietHours) {
        writes += quietHours
        state.value = quietHours
    }
}
