package com.faith.medicamentos.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "medication_times",
    foreignKeys = [
        ForeignKey(
            entity = Medication::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["medicationId"])]
)
data class MedicationTime(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val medicationId: Int,
    val hour: Int,
    val minute: Int,
    val isActive: Boolean = true
)
