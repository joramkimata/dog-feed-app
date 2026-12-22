package tz.co.izwebgroup.dogfeed.data.repository

import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import kotlinx.coroutines.flow.Flow

interface PetRepository {
    fun observePets(): Flow<List<Pet>>

    fun observePet(petId: Long): Flow<Pet?>

    suspend fun getPet(petId: Long): Pet?

    /** Inserts when [Pet.id] is 0, updates otherwise; returns the pet id. */
    suspend fun upsertPet(pet: Pet): Long

    /** No-op when the pet does not exist. Cascades to schedules and logs. */
    suspend fun deletePet(petId: Long)
}
