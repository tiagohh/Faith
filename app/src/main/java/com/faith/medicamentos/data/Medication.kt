package com.faith.medicamentos.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "medications")
data class Medication(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val dosage: String,
    val instructions: String,
    val isAsNeeded: Boolean = false,
    val isActive: Boolean = true
)
