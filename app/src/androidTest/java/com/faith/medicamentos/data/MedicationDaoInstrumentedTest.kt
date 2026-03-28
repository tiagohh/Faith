package com.faith.medicamentos.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented Room DAO tests — run on a real device or emulator.
 *
 * These mirror the Robolectric unit tests but execute against the real SQLite engine
 * provided by the Android runtime. Flow collection is tested using Turbine.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class MedicationDaoInstrumentedTest {

    private lateinit var db: MedicationDatabase
    private lateinit var dao: MedicationDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedicationDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.medicationDao()
    }

    @After
    fun closeDb() {
        db.close()
    }

    // --- Basic insert and retrieve ---

    @Test
    fun insertAndRetrieveMedication() = runTest {
        val medication = Medication(
            name = "Axetilcefuroxima", dosage = "500mg",
            instructions = "1 cp a cada 12h", isAsNeeded = false, isActive = true
        )
        val id = dao.insertMedication(medication).toInt()
        val retrieved = dao.getMedicationById(id)

        assertNotNull(retrieved)
        assertEquals("Axetilcefuroxima", retrieved!!.name)
        assertEquals("500mg", retrieved.dosage)
    }

    @Test
    fun getMedicationByIdReturnsNullForMissingId() = runTest {
        val result = dao.getMedicationById(99999)
        assertNull(result)
    }

    // --- Insert medication and times, query with @Relation ---

    @Test
    fun insertMedicationWithTimesAndQueryRelation() = runTest {
        val medId = dao.insertMedication(
            Medication(name = "Metronidazol", dosage = "250mg", instructions = "", isActive = true)
        ).toInt()
        dao.insertTimes(listOf(
            MedicationTime(medicationId = medId, hour = 8, minute = 0),
            MedicationTime(medicationId = medId, hour = 16, minute = 0),
            MedicationTime(medicationId = medId, hour = 0, minute = 0)
        ))

        val result = dao.getMedicationWithTimes(medId)

        assertNotNull(result)
        assertEquals(3, result!!.times.size)
        assertTrue(result.times.all { it.medicationId == medId })
    }

    // --- CASCADE delete ---

    @Test
    fun deleteMedicationCascadesToTimes() = runTest {
        val medId = dao.insertMedication(
            Medication(name = "CascadeTest", dosage = "10mg", instructions = "", isActive = true)
        ).toInt()
        dao.insertTime(MedicationTime(medicationId = medId, hour = 9, minute = 0))
        dao.insertTime(MedicationTime(medicationId = medId, hour = 21, minute = 0))

        assertEquals(2, dao.getAllActiveTimes().size)

        dao.deleteMedication(dao.getMedicationById(medId)!!)

        val remaining = dao.getAllActiveTimes()
        assertTrue("Times must be empty after cascade delete", remaining.isEmpty())
    }

    // --- getAllActiveTimes only returns active times ---

    @Test
    fun getAllActiveTimesOnlyReturnsActiveTimes() = runTest {
        val medId = dao.insertMedication(
            Medication(name = "FilterTest", dosage = "", instructions = "", isActive = true)
        ).toInt()
        dao.insertTime(MedicationTime(medicationId = medId, hour = 8, minute = 0, isActive = true))
        dao.insertTime(MedicationTime(medicationId = medId, hour = 14, minute = 0, isActive = false))
        dao.insertTime(MedicationTime(medicationId = medId, hour = 20, minute = 0, isActive = true))

        val active = dao.getAllActiveTimes()

        assertEquals(2, active.size)
        assertTrue(active.all { it.isActive })
    }

    // --- Flow emissions with Turbine ---

    @Test
    fun getAllMedicationsFlowEmitsOnInsert() = runTest {
        dao.getAllMedications().test {
            val initial = awaitItem()
            assertTrue(initial.isEmpty())

            dao.insertMedication(
                Medication(name = "FlowMed", dosage = "50mg", instructions = "", isActive = true)
            )

            val afterInsert = awaitItem()
            assertEquals(1, afterInsert.size)
            assertEquals("FlowMed", afterInsert[0].name)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun getAllMedicationsFlowEmitsOnDelete() = runTest {
        val medId = dao.insertMedication(
            Medication(name = "DeleteFlow", dosage = "", instructions = "", isActive = true)
        ).toInt()

        dao.getAllMedications().test {
            val withOne = awaitItem()
            assertEquals(1, withOne.size)

            dao.deleteMedication(dao.getMedicationById(medId)!!)

            val afterDelete = awaitItem()
            assertTrue(afterDelete.isEmpty())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun getTimesForMedicationFlowEmitsOnInsert() = runTest {
        val medId = dao.insertMedication(
            Medication(name = "TimesFlow", dosage = "", instructions = "", isActive = true)
        ).toInt()

        dao.getTimesForMedication(medId).test {
            val initial = awaitItem()
            assertTrue(initial.isEmpty())

            dao.insertTime(MedicationTime(medicationId = medId, hour = 10, minute = 0))

            val afterInsert = awaitItem()
            assertEquals(1, afterInsert.size)
            assertEquals(10, afterInsert[0].hour)

            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- Toggle active ---

    @Test
    fun toggleActivePersistsCorrectly() = runTest {
        val medId = dao.insertMedication(
            Medication(name = "ToggleTest", dosage = "", instructions = "", isActive = true)
        ).toInt()

        val original = dao.getMedicationById(medId)!!
        dao.updateMedication(original.copy(isActive = false))

        val updated = dao.getMedicationById(medId)!!
        assertEquals(false, updated.isActive)

        dao.updateMedication(updated.copy(isActive = true))
        val restored = dao.getMedicationById(medId)!!
        assertEquals(true, restored.isActive)
    }

    // --- Update fields ---

    @Test
    fun updateMedicationChangesNameAndDosage() = runTest {
        val medId = dao.insertMedication(
            Medication(name = "OldName", dosage = "100mg", instructions = "", isActive = true)
        ).toInt()

        val medication = dao.getMedicationById(medId)!!
        dao.updateMedication(medication.copy(name = "NewName", dosage = "200mg"))

        val updated = dao.getMedicationById(medId)!!
        assertEquals("NewName", updated.name)
        assertEquals("200mg", updated.dosage)
    }

    // --- Multiple medications with multiple times ---

    @Test
    fun multipleMedicationsWithMultipleTimesStoredAndRetrievedIndependently() = runTest {
        val med1Id = dao.insertMedication(
            Medication(name = "Dipirona", dosage = "1g", instructions = "", isAsNeeded = true, isActive = true)
        ).toInt()
        val med2Id = dao.insertMedication(
            Medication(name = "Pantoprazol", dosage = "40mg", instructions = "", isActive = true)
        ).toInt()

        dao.insertTimes(listOf(
            MedicationTime(medicationId = med1Id, hour = 8, minute = 0),
            MedicationTime(medicationId = med1Id, hour = 14, minute = 0),
            MedicationTime(medicationId = med1Id, hour = 20, minute = 0),
            MedicationTime(medicationId = med1Id, hour = 2, minute = 0)
        ))
        dao.insertTime(MedicationTime(medicationId = med2Id, hour = 7, minute = 0))

        val withTimes1 = dao.getMedicationWithTimes(med1Id)!!
        val withTimes2 = dao.getMedicationWithTimes(med2Id)!!

        assertEquals(4, withTimes1.times.size)
        assertEquals(1, withTimes2.times.size)
        assertTrue(withTimes1.medication.isAsNeeded)
        assertEquals(7, withTimes2.times[0].hour)
    }

    // --- getAllActiveTimesWithMedication flow ---

    @Test
    fun getAllActiveTimesWithMedicationFlowEmitsCorrectData() = runTest {
        val medId = dao.insertMedication(
            Medication(name = "Luftal Max", dosage = "125mg", instructions = "", isActive = true)
        ).toInt()
        dao.insertTimes(listOf(
            MedicationTime(medicationId = medId, hour = 8, minute = 0),
            MedicationTime(medicationId = medId, hour = 16, minute = 0),
            MedicationTime(medicationId = medId, hour = 0, minute = 0)
        ))

        dao.getAllActiveTimesWithMedication().test {
            val result = awaitItem()
            assertEquals(1, result.size)
            assertEquals("Luftal Max", result[0].medication.name)
            assertEquals(3, result[0].times.size)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
