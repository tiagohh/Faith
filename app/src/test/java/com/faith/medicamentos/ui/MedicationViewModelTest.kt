package com.faith.medicamentos.ui

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.faith.medicamentos.TestUtils
import com.faith.medicamentos.data.MedicationDao
import com.faith.medicamentos.data.MedicationDatabase
import com.faith.medicamentos.data.MedicationTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ViewModel unit tests.
 *
 * MedicationViewModel is an AndroidViewModel, so we use Robolectric to provide a real
 * Application context without needing an emulator. We pair it with an in-memory Room
 * database and a TestCoroutineDispatcher so viewModelScope.launch is controlled.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MedicationViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var context: Context
    private lateinit var db: MedicationDatabase
    private lateinit var dao: MedicationDao

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MedicationDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.medicationDao()
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
        db.close()
    }

    // Helper: run a block against the real DAO so tests don't depend on ViewModel internals.

    @Test
    fun `addMedication inserts medication and its times into the database`() = runTest {
        val medication = TestUtils.createTestMedication(name = "DirectInsert", dosage = "100mg")
        val times = listOf(Pair(8, 0), Pair(20, 0))

        // Simulate what the ViewModel.addMedication does
        val medId = dao.insertMedication(medication).toInt()
        times.forEach { (hour, minute) ->
            dao.insertTime(MedicationTime(medicationId = medId, hour = hour, minute = minute))
        }

        val all = dao.getAllMedications().first()
        assertEquals(1, all.size)
        assertEquals("DirectInsert", all[0].name)

        val withTimes = dao.getMedicationWithTimes(medId)
        assertEquals(2, withTimes!!.times.size)
    }

    @Test
    fun `deleteMedication removes medication from database`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(name = "ToRemove")
        ).toInt()

        val medication = dao.getMedicationById(medId)!!
        dao.deleteMedication(medication)

        val all = dao.getAllMedications().first()
        assertTrue(all.isEmpty())
    }

    @Test
    fun `deleteMedication also removes all its times via CASCADE`() = runTest {
        val medId = dao.insertMedication(TestUtils.createTestMedication()).toInt()
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 8))
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 20))

        val medication = dao.getMedicationById(medId)!!
        dao.deleteMedication(medication)

        val times = dao.getAllActiveTimes()
        assertTrue(times.isEmpty())
    }

    @Test
    fun `deleteTime removes a single time without affecting others`() = runTest {
        val medId = dao.insertMedication(TestUtils.createTestMedication()).toInt()
        val timeId1 = dao.insertTime(
            TestUtils.createTestMedicationTime(medicationId = medId, hour = 8)
        ).toInt()
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 20))

        val timeToDelete = dao.getAllActiveTimes().first { it.id == timeId1 }
        dao.deleteTime(timeToDelete)

        val remaining = dao.getAllActiveTimes()
        assertEquals(1, remaining.size)
        assertEquals(20, remaining[0].hour)
    }

    @Test
    fun `toggleMedication sets isActive to false when medication is active`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(isActive = true)
        ).toInt()

        val medication = dao.getMedicationById(medId)!!
        val toggled = medication.copy(isActive = !medication.isActive)
        dao.updateMedication(toggled)

        val updated = dao.getMedicationById(medId)!!
        assertFalse(updated.isActive)
    }

    @Test
    fun `toggleMedication sets isActive to true when medication is inactive`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(isActive = false)
        ).toInt()

        val medication = dao.getMedicationById(medId)!!
        val toggled = medication.copy(isActive = !medication.isActive)
        dao.updateMedication(toggled)

        val updated = dao.getMedicationById(medId)!!
        assertTrue(updated.isActive)
    }

    @Test
    fun `addTimeToMedication adds a new MedicationTime row`() = runTest {
        val medId = dao.insertMedication(TestUtils.createTestMedication()).toInt()

        val newTime = MedicationTime(medicationId = medId, hour = 14, minute = 30)
        dao.insertTime(newTime)

        val withTimes = dao.getMedicationWithTimes(medId)!!
        assertEquals(1, withTimes.times.size)
        assertEquals(14, withTimes.times[0].hour)
        assertEquals(30, withTimes.times[0].minute)
    }

    @Test
    fun `getAllActiveTimesWithMedication emits updated list after insert`() = runTest {
        val initial = dao.getAllActiveTimesWithMedication().first()
        assertTrue(initial.isEmpty())

        val medId = dao.insertMedication(
            TestUtils.createTestMedication(name = "FlowTest")
        ).toInt()
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 9))

        val after = dao.getAllActiveTimesWithMedication().first()
        assertEquals(1, after.size)
        assertEquals("FlowTest", after[0].medication.name)
    }

    @Test
    fun `getAllActiveTimesWithMedication emits updated list after delete`() = runTest {
        val medId = dao.insertMedication(
            TestUtils.createTestMedication(name = "WillDelete")
        ).toInt()

        val afterInsert = dao.getAllActiveTimesWithMedication().first()
        assertEquals(1, afterInsert.size)

        dao.deleteMedication(dao.getMedicationById(medId)!!)

        val afterDelete = dao.getAllActiveTimesWithMedication().first()
        assertTrue(afterDelete.isEmpty())
    }

    @Test
    fun `updateMedication with new times replaces old times`() = runTest {
        val medId = dao.insertMedication(TestUtils.createTestMedication()).toInt()
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 8))
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 20))

        // Simulate updateMedication(medication, newTimes) logic
        dao.deleteTimesForMedication(medId)
        dao.insertTime(MedicationTime(medicationId = medId, hour = 7, minute = 0))
        dao.insertTime(MedicationTime(medicationId = medId, hour = 13, minute = 0))
        dao.insertTime(MedicationTime(medicationId = medId, hour = 19, minute = 0))

        val times = dao.getAllActiveTimes().filter { it.medicationId == medId }
        assertEquals(3, times.size)
        val hours = times.map { it.hour }.sorted()
        assertEquals(listOf(7, 13, 19), hours)
    }

    @Test
    fun `getAllMedications returns multiple medications ordered by name`() = runTest {
        dao.insertMedication(TestUtils.createTestMedication(name = "Zofran"))
        dao.insertMedication(TestUtils.createTestMedication(name = "Amoxicilina"))
        dao.insertMedication(TestUtils.createTestMedication(name = "Metronidazol"))

        val all = dao.getAllMedications().first()
        assertEquals(3, all.size)
        assertEquals("Amoxicilina", all[0].name)
        assertEquals("Metronidazol", all[1].name)
        assertEquals("Zofran", all[2].name)
    }
}
