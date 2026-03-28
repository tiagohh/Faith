package com.faith.medicamentos.data

import androidx.room.Embedded
import androidx.room.Relation

data class MedicationWithTimes(
    @Embedded val medication: Medication,
    @Relation(
        parentColumn = "id",
        entityColumn = "medicationId"
    )
    val times: List<MedicationTime>
)
