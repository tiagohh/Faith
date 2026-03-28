package com.faith.medicamentos.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.faith.medicamentos.TestUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MedicationDaoTest {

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

    // --- Insert and retrieve medication ---

    @Test
    fun `insertMedication and getAllMedications returns the inserted medication`() = runTest {
        val medication = TestUtils.createTestMedication(name = "Amoxicilina", dosage = "500mg")
        dao.insertMedication(medication)

        val all = dao.getAllMedications().first()

        assertEquals(1, all.size)
        assertEquals("Amoxicilina", all[0].name)
        assertEquals("500mg", all[0].dosage)
    }

    @Test
    fun `insertMedication returns auto-generated id greater than zero`() = runTest {
        val medication = TestUtils.createTestMedication(name = "Ibuprofeno")
        val id = dao.insertMedication(medication)

        assertTrue("Returned ID must be > 0", id > 0)
    }

    @Test
    fun `getMedicationById returns the correct medication`() = runTest {
        val medication = TestUtils.createTestMedication(name = "Paracetamol")
        val id = dao.insertMedication(medication).toInt()

        val result = dao.getMedicationById(id)

        assertNotNull(result)
        assertEquals("Paracetamol", result!!.name)
        assertEquals(id, result.id)
    }

    @Test
    fun `getMedicationById returns null for missing id`() = runTest {
        val result = dao.getMedicationById(9999)

        assertNull(result)
    }

    // --- Insert medication and times, query with @Relation ---

    @Test
    fun `getMedicationWithTimes returns embedded medication with related times`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(name = "Cetoprofeno")
        ).toInt()
        dao.insertTimes(listOf(
            TestUtils.createTestMedicationTime(medicationId = medId, hour = 8, minute = 0),
            TestUtils.createTestMedicationTime(medicationId = medId, hour = 20, minute = 0)
        ))

        val result = dao.getMedicationWithTimes(medId)

        assertNotNull(result)
        assertEquals("Cetoprofeno", result!!.medication.name)
        assertEquals(2, result.times.size)
        val hours = result.times.map { it.hour }.sorted()
        assertEquals(listOf(8, 20), hours)
    }

    @Test
    fun `getAllActiveTimesWithMedication flow emits medication with all its times`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(name = "Metronidazol")
        ).toInt()
        dao.insertTimes(listOf(
            TestUtils.createTestMedicationTime(medicationId = medId, hour = 8, minute = 0),
            TestUtils.createTestMedicationTime(medicationId = medId, hour = 16, minute = 0),
            TestUtils.createTestMedicationTime(medicationId = medId, hour = 0, minute = 0)
        ))

        val result = dao.getAllActiveTimesWithMedication().first()

        assertEquals(1, result.size)
        assertEquals(3, result[0].times.size)
    }

    // --- Delete medication cascades to its times ---

    @Test
    fun `deleteMedication cascades to medication_times table`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(name = "TestCascade")
        ).toInt()
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 9, minute = 0))
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 21, minute = 0))

        // Confirm times exist before deletion
        val beforeDelete = dao.getAllActiveTimes()
        assertEquals(2, beforeDelete.size)

        val medication = dao.getMedicationById(medId)!!
        dao.deleteMedication(medication)

        val afterDelete = dao.getAllActiveTimes()
        assertTrue("Times should be empty after cascade delete", afterDelete.isEmpty())
    }

    // --- getAllActiveTimes() only returns active times ---

    @Test
    fun `getAllActiveTimes returns only times where isActive is true`() = runTest {
        val medId = dao.insertMedication(TestUtils.createTestMedication()).toInt()
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 8, isActive = true))
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 14, isActive = false))
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 20, isActive = true))

        val activeTimes = dao.getAllActiveTimes()

        assertEquals(2, activeTimes.size)
        assertTrue(activeTimes.all { it.isActive })
        val hours = activeTimes.map { it.hour }.sorted()
        assertEquals(listOf(8, 20), hours)
    }

    @Test
    fun `getAllActiveTimes returns empty list when no active times exist`() = runTest {
        val medId = dao.insertMedication(TestUtils.createTestMedication()).toInt()
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, isActive = false))

        val activeTimes = dao.getAllActiveTimes()

        assertTrue(activeTimes.isEmpty())
    }

    // --- toggleActive on medication ---

    @Test
    fun `updateMedication toggles isActive field correctly`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(isActive = true)
        ).toInt()

        val medication = dao.getMedicationById(medId)!!
        dao.updateMedication(medication.copy(isActive = false))

        val updated = dao.getMedicationById(medId)!!
        assertEquals(false, updated.isActive)
    }

    @Test
    fun `updateMedication toggles isActive back to true`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(isActive = false)
        ).toInt()

        val medication = dao.getMedicationById(medId)!!
        dao.updateMedication(medication.copy(isActive = true))

        val updated = dao.getMedicationById(medId)!!
        assertEquals(true, updated.isActive)
    }

    // --- Update medication fields ---

    @Test
    fun `updateMedication changes name and dosage`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(name = "OldName", dosage = "100mg")
        ).toInt()

        val medication = dao.getMedicationById(medId)!!
        dao.updateMedication(medication.copy(name = "NewName", dosage = "200mg"))

        val updated = dao.getMedicationById(medId)!!
        assertEquals("NewName", updated.name)
        assertEquals("200mg", updated.dosage)
    }

    @Test
    fun `updateMedication changes instructions field`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(instructions = "Take once daily")
        ).toInt()

        val medication = dao.getMedicationById(medId)!!
        dao.updateMedication(medication.copy(instructions = "Take twice daily"))

        val updated = dao.getMedicationById(medId)!!
        assertEquals("Take twice daily", updated.instructions)
    }

    // --- Multiple medications with multiple times each ---

    @Test
    fun `multiple medications with multiple times are stored and retrieved independently`() = runTest {
        val med1Id = dao.insertMedication(TestUtils.createTestMedication(name = "MedA")).toInt()
        val med2Id = dao.insertMedication(TestUtils.createTestMedication(name = "MedB")).toInt()

        dao.insertTimes(listOf(
            TestUtils.createTestMedicationTime(medicationId = med1Id, hour = 8),
            TestUtils.createTestMedicationTime(medicationId = med1Id, hour = 20)
        ))
        dao.insertTimes(listOf(
            TestUtils.createTestMedicationTime(medicationId = med2Id, hour = 7),
            TestUtils.createTestMedicationTime(medicationId = med2Id, hour = 12),
            TestUtils.createTestMedicationTime(medicationId = med2Id, hour = 19)
        ))

        val withTimes1 = dao.getMedicationWithTimes(med1Id)!!
        val withTimes2 = dao.getMedicationWithTimes(med2Id)!!

        assertEquals(2, withTimes1.times.size)
        assertEquals(3, withTimes2.times.size)
        assertTrue(withTimes1.times.all { it.medicationId == med1Id })
        assertTrue(withTimes2.times.all { it.medicationId == med2Id })
    }

    @Test
    fun `getAllMedications returns all inserted medications ordered by name`() = runTest {
        dao.insertMedication(TestUtils.createTestMedication(name = "Zebra"))
        dao.insertMedication(TestUtils.createTestMedication(name = "Alpha"))
        dao.insertMedication(TestUtils.createTestMedication(name = "Middle"))

        val all = dao.getAllMedications().first()

        assertEquals(3, all.size)
        assertEquals("Alpha", all[0].name)
        assertEquals("Middle", all[1].name)
        assertEquals("Zebra", all[2].name)
    }

    // --- Flow emission on insert/delete ---

    @Test
    fun `getAllMedications flow emits updated list after insert`() = runTest {
        val initial = dao.getAllMedications().first()
        assertTrue(initial.isEmpty())

        dao.insertMedication(TestUtils.createTestMedication(name = "NewMed"))

        val afterInsert = dao.getAllMedications().first()
        assertEquals(1, afterInsert.size)
        assertEquals("NewMed", afterInsert[0].name)
    }

    @Test
    fun `getAllMedications flow emits updated list after delete`() = runTest {
        val medId = dao.insertMedication(TestUtils.createTestMedication(name = "ToDelete")).toInt()
        val afterInsert = dao.getAllMedications().first()
        assertEquals(1, afterInsert.size)

        val medication = dao.getMedicationById(medId)!!
        dao.deleteMedication(medication)

        val afterDelete = dao.getAllMedications().first()
        assertTrue(afterDelete.isEmpty())
    }

    // --- deleteTime removes single time ---

    @Test
    fun `deleteTime removes only the targeted time without affecting others`() = runTest {
        val medId = dao.insertMedication(TestUtils.createTestMedication()).toInt()
        val timeId1 = dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 8)).toInt()
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 20))

        val timeToDelete = dao.getAllActiveTimes().first { it.id == timeId1 }
        dao.deleteTime(timeToDelete)

        val remaining = dao.getAllActiveTimes()
        assertEquals(1, remaining.size)
        assertEquals(20, remaining[0].hour)
    }

    // --- deleteTimesForMedication removes all times for a medication ---

    @Test
    fun `deleteTimesForMedication removes all times for a given medication`() = runTest {
        val med1Id = dao.insertMedication(TestUtils.createTestMedication(name = "Med1")).toInt()
        val med2Id = dao.insertMedication(TestUtils.createTestMedication(name = "Med2")).toInt()

        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = med1Id, hour = 8))
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = med1Id, hour = 20))
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = med2Id, hour = 10))

        dao.deleteTimesForMedication(med1Id)

        val remaining = dao.getAllActiveTimes()
        assertEquals(1, remaining.size)
        assertEquals(med2Id, remaining[0].medicationId)
    }

    // --- insertTime returns auto-generated id ---

    @Test
    fun `insertTime returns non-zero id`() = runTest {
        val medId = dao.insertMedication(TestUtils.createTestMedication()).toInt()
        val timeId = dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId))

        assertTrue(timeId > 0)
    }

    // --- isAsNeeded field is persisted ---

    @Test
    fun `isAsNeeded flag is stored and retrieved correctly`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(isAsNeeded = true)
        ).toInt()

        val retrieved = dao.getMedicationById(medId)!!
        assertEquals(true, retrieved.isAsNeeded)
    }
}
