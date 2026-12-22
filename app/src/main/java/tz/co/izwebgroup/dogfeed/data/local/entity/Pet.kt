package tz.co.izwebgroup.dogfeed.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pets")
data class Pet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Content URI (or file path) of the pet photo; null until the user picks one. */
    val photoUri: String?,
    val notes: String?,
)
