package tz.co.izwebgroup.dogfeed.data.repository

import tz.co.izwebgroup.dogfeed.data.local.dao.PetDao
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultPetRepository @Inject constructor(
    private val petDao: PetDao,
) : PetRepository {

    override fun observePets(): Flow<List<Pet>> = petDao.observeAll()

    override fun observePet(petId: Long): Flow<Pet?> = petDao.observeById(petId)

    override suspend fun getPet(petId: Long): Pet? = petDao.getById(petId)

    override suspend fun upsertPet(pet: Pet): Long = when {
        pet.id == 0L -> petDao.insert(pet)
        else -> {
            petDao.update(pet)
            pet.id
        }
    }

    override suspend fun deletePet(petId: Long) {
        val pet = petDao.getById(petId) ?: return
        petDao.delete(pet)
    }
}
