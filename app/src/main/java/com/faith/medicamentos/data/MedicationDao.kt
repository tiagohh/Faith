package com.faith.medicamentos.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {

    // --- Medication queries ---

    @Query("SELECT * FROM medications ORDER BY name ASC")
    fun getAllMedications(): Flow<List<Medication>>

    @Query("SELECT * FROM medications WHERE id = :id")
    suspend fun getMedicationById(id: Int): Medication?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedication(medication: Medication): Long

    @Update
    suspend fun updateMedication(medication: Medication)

    @Delete
    suspend fun deleteMedication(medication: Medication)

    // --- MedicationTime queries ---

    @Query("SELECT * FROM medication_times WHERE medicationId = :medicationId ORDER BY hour ASC, minute ASC")
    fun getTimesForMedication(medicationId: Int): Flow<List<MedicationTime>>

    @Query("SELECT * FROM medication_times WHERE isActive = 1")
    suspend fun getAllActiveTimes(): List<MedicationTime>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTime(time: MedicationTime): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimes(times: List<MedicationTime>)

    @Update
    suspend fun updateTime(time: MedicationTime)

    @Delete
    suspend fun deleteTime(time: MedicationTime)

    @Query("DELETE FROM medication_times WHERE medicationId = :medicationId")
    suspend fun deleteTimesForMedication(medicationId: Int)

    // --- Combined queries ---

    @Transaction
    @Query("SELECT * FROM medications ORDER BY name ASC")
    fun getAllActiveTimesWithMedication(): Flow<List<MedicationWithTimes>>

    @Transaction
    @Query("SELECT * FROM medications WHERE id = :medicationId")
    suspend fun getMedicationWithTimes(medicationId: Int): MedicationWithTimes?
}
