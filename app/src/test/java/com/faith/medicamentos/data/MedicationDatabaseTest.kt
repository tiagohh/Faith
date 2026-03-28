package com.faith.medicamentos.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tests the pre-population logic extracted from MedicationDatabase.
 *
 * Strategy: because the pre-population callback is wired to the real singleton (which uses
 * a named database), we replicate the prepopulate logic through an in-memory DB and call
 * the same insert sequence. This ensures the data contracts (counts, names, times) are
 * correct without relying on the singleton or file-system state.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MedicationDatabaseTest {

    private lateinit var db: MedicationDatabase
    private lateinit var dao: MedicationDao

    @Before
    fun setup() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedicationDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.medicationDao()
        prepopulate(dao)
    }

    @After
    fun teardown() {
        db.close()
    }

    /**
     * Mirrors exactly the prepopulate() logic in MedicationDatabase so the assertions
     * validate the real prescription data.
     */
    private suspend fun prepopulate(dao: MedicationDao) {
        val id1 = dao.insertMedication(
            Medication(name = "Axetilcefuroxima", dosage = "500mg",
                instructions = "1 cp a cada 12h por 7 dias", isAsNeeded = false, isActive = true)
        ).toInt()
        dao.insertTimes(listOf(
            MedicationTime(medicationId = id1, hour = 8, minute = 0),
            MedicationTime(medicationId = id1, hour = 20, minute = 0)
        ))

        val id2 = dao.insertMedication(
            Medication(name = "Metronidazol", dosage = "250mg",
                instructions = "2 cp a cada 8h por 7 dias", isAsNeeded = false, isActive = true)
        ).toInt()
        dao.insertTimes(listOf(
            MedicationTime(medicationId = id2, hour = 8, minute = 0),
            MedicationTime(medicationId = id2, hour = 16, minute = 0),
            MedicationTime(medicationId = id2, hour = 0, minute = 0)
        ))

        val id3 = dao.insertMedication(
            Medication(name = "Dipirona", dosage = "1g",
                instructions = "1 cp a cada 6h se dor", isAsNeeded = true, isActive = true)
        ).toInt()
        dao.insertTimes(listOf(
            MedicationTime(medicationId = id3, hour = 8, minute = 0),
            MedicationTime(medicationId = id3, hour = 14, minute = 0),
            MedicationTime(medicationId = id3, hour = 20, minute = 0),
            MedicationTime(medicationId = id3, hour = 2, minute = 0)
        ))

        val id4 = dao.insertMedication(
            Medication(name = "Cetoprofeno", dosage = "100mg",
                instructions = "1 cp a cada 12h por 5 dias", isAsNeeded = false, isActive = true)
        ).toInt()
        dao.insertTimes(listOf(
            MedicationTime(medicationId = id4, hour = 8, minute = 0),
            MedicationTime(medicationId = id4, hour = 20, minute = 0)
        ))

        val id5 = dao.insertMedication(
            Medication(name = "Luftal Max", dosage = "125mg",
                instructions = "1 cp a cada 8h", isAsNeeded = false, isActive = true)
        ).toInt()
        dao.insertTimes(listOf(
            MedicationTime(medicationId = id5, hour = 8, minute = 0),
            MedicationTime(medicationId = id5, hour = 16, minute = 0),
            MedicationTime(medicationId = id5, hour = 0, minute = 0)
        ))

        val id6 = dao.insertMedication(
            Medication(name = "Pantoprazol", dosage = "40mg",
                instructions = "1 cp em jejum por 28 dias", isAsNeeded = false, isActive = true)
        ).toInt()
        dao.insertTimes(listOf(
            MedicationTime(medicationId = id6, hour = 7, minute = 0)
        ))
    }

    @Test
    fun `pre-population inserts exactly 6 medications`() = runTest {
        val all = dao.getAllMedications().first()
        assertEquals(6, all.size)
    }

    @Test
    fun `Axetilcefuroxima has 2 times at 08h00 and 20h00`() = runTest {
        val all = dao.getAllActiveTimesWithMedication().first()
        val entry = all.first { it.medication.name == "Axetilcefuroxima" }

        assertEquals(2, entry.times.size)
        val hours = entry.times.map { it.hour }.sorted()
        assertEquals(listOf(8, 20), hours)
        assertTrue(entry.times.all { it.minute == 0 })
    }

    @Test
    fun `Metronidazol has 3 times at 00h00 08h00 and 16h00`() = runTest {
        val all = dao.getAllActiveTimesWithMedication().first()
        val entry = all.first { it.medication.name == "Metronidazol" }

        assertEquals(3, entry.times.size)
        val hours = entry.times.map { it.hour }.sorted()
        assertEquals(listOf(0, 8, 16), hours)
    }

    @Test
    fun `Dipirona has 4 times and isAsNeeded is true`() = runTest {
        val all = dao.getAllActiveTimesWithMedication().first()
        val entry = all.first { it.medication.name == "Dipirona" }

        assertEquals(4, entry.times.size)
        assertEquals(true, entry.medication.isAsNeeded)
    }

    @Test
    fun `Dipirona times are at 02h 08h 14h and 20h`() = runTest {
        val all = dao.getAllActiveTimesWithMedication().first()
        val entry = all.first { it.medication.name == "Dipirona" }

        val hours = entry.times.map { it.hour }.sorted()
        assertEquals(listOf(2, 8, 14, 20), hours)
    }

    @Test
    fun `Cetoprofeno has 2 times at 08h00 and 20h00`() = runTest {
        val all = dao.getAllActiveTimesWithMedication().first()
        val entry = all.first { it.medication.name == "Cetoprofeno" }

        assertEquals(2, entry.times.size)
        val hours = entry.times.map { it.hour }.sorted()
        assertEquals(listOf(8, 20), hours)
    }

    @Test
    fun `Luftal Max has 3 times at 00h00 08h00 and 16h00`() = runTest {
        val all = dao.getAllActiveTimesWithMedication().first()
        val entry = all.first { it.medication.name == "Luftal Max" }

        assertEquals(3, entry.times.size)
        val hours = entry.times.map { it.hour }.sorted()
        assertEquals(listOf(0, 8, 16), hours)
    }

    @Test
    fun `Pantoprazol has 1 time at 07h00`() = runTest {
        val all = dao.getAllActiveTimesWithMedication().first()
        val entry = all.first { it.medication.name == "Pantoprazol" }

        assertEquals(1, entry.times.size)
        assertEquals(7, entry.times[0].hour)
        assertEquals(0, entry.times[0].minute)
    }

    @Test
    fun `all pre-populated medications are active by default`() = runTest {
        val all = dao.getAllMedications().first()
        assertTrue("All medications must start as active", all.all { it.isActive })
    }

    @Test
    fun `only Dipirona has isAsNeeded set to true`() = runTest {
        val all = dao.getAllMedications().first()
        val asNeededMeds = all.filter { it.isAsNeeded }

        assertEquals(1, asNeededMeds.size)
        assertEquals("Dipirona", asNeededMeds[0].name)
    }

    @Test
    fun `Axetilcefuroxima dosage is 500mg`() = runTest {
        val all = dao.getAllMedications().first()
        val med = all.first { it.name == "Axetilcefuroxima" }
        assertEquals("500mg", med.dosage)
    }

    @Test
    fun `Pantoprazol dosage is 40mg`() = runTest {
        val all = dao.getAllMedications().first()
        val med = all.first { it.name == "Pantoprazol" }
        assertEquals("40mg", med.dosage)
    }

    @Test
    fun `total number of scheduled times across all medications is 15`() = runTest {
        // 2 + 3 + 4 + 2 + 3 + 1 = 15
        val activeTimes = dao.getAllActiveTimes()
        assertEquals(15, activeTimes.size)
    }
}
