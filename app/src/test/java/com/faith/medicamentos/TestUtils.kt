package com.faith.medicamentos

import android.content.Context
import androidx.room.Room
import com.faith.medicamentos.data.Medication
import com.faith.medicamentos.data.MedicationDatabase
import com.faith.medicamentos.data.MedicationTime

/**
 * Factory helpers shared across all unit-test and instrumented-test suites.
 */
object TestUtils {

    fun createTestMedication(
        id: Int = 0,
        name: String = "TestMed",
        dosage: String = "100mg",
        instructions: String = "Take once",
        isActive: Boolean = true,
        isAsNeeded: Boolean = false
    ): Medication = Medication(
        id = id,
        name = name,
        dosage = dosage,
        instructions = instructions,
        isActive = isActive,
        isAsNeeded = isAsNeeded
    )

    fun createTestMedicationTime(
        id: Int = 0,
        medicationId: Int,
        hour: Int = 8,
        minute: Int = 0,
        isActive: Boolean = true
    ): MedicationTime = MedicationTime(
        id = id,
        medicationId = medicationId,
        hour = hour,
        minute = minute,
        isActive = isActive
    )

    fun createInMemoryDatabase(context: Context): MedicationDatabase =
        Room.inMemoryDatabaseBuilder(context, MedicationDatabase::class.java)
            .allowMainThreadQueries()
            .build()
}
