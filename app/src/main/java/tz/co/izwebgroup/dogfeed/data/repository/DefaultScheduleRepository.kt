package tz.co.izwebgroup.dogfeed.data.repository

import tz.co.izwebgroup.dogfeed.data.local.dao.ScheduleDao
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultScheduleRepository @Inject constructor(
    private val scheduleDao: ScheduleDao,
) : ScheduleRepository {

    override fun observeSchedulesForPet(petId: Long): Flow<List<FeedingSchedule>> =
        scheduleDao.observeForPet(petId)

    override fun observeAllSchedules(): Flow<List<FeedingSchedule>> = scheduleDao.observeAll()

    override fun observeEnabledSchedules(): Flow<List<FeedingSchedule>> =
        scheduleDao.observeEnabled()

    override suspend fun getSchedule(scheduleId: Long): FeedingSchedule? =
        scheduleDao.getById(scheduleId)

    override suspend fun getNextFeed(nowEpochSec: Long): FeedingSchedule? =
        scheduleDao.observeNextFeed(nowEpochSec).first()

    override suspend fun upsertSchedule(schedule: FeedingSchedule): Long = when {
        schedule.id == 0L -> scheduleDao.insert(schedule)
        else -> {
            scheduleDao.update(schedule)
            schedule.id
        }
    }

    override suspend fun deleteSchedule(scheduleId: Long) {
        val schedule = scheduleDao.getById(scheduleId) ?: return
        scheduleDao.delete(schedule)
    }

    override suspend fun setEnabled(scheduleId: Long, enabled: Boolean) =
        scheduleDao.setEnabled(scheduleId, enabled)
}
