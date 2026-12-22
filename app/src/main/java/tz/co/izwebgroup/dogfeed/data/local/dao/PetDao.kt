package tz.co.izwebgroup.dogfeed.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import kotlinx.coroutines.flow.Flow

@Dao
interface PetDao {
    @Query("SELECT * FROM pets ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<Pet>>

    @Query("SELECT * FROM pets WHERE id = :petId")
    fun observeById(petId: Long): Flow<Pet?>

    @Query("SELECT * FROM pets WHERE id = :petId")
    suspend fun getById(petId: Long): Pet?

    @Insert
    suspend fun insert(pet: Pet): Long

    @Update
    suspend fun update(pet: Pet)

    /** Cascades to this pet's schedules and logs (see FeedingSchedule/FeedingLog FKs). */
    @Delete
    suspend fun delete(pet: Pet)

    @Query("SELECT COUNT(*) FROM pets")
    suspend fun count(): Int
}
