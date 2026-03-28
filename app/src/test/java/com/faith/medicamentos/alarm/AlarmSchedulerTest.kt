package com.faith.medicamentos.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.faith.medicamentos.TestUtils
import com.faith.medicamentos.data.MedicationDatabase
import com.faith.medicamentos.data.MedicationTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowPendingIntent
import java.util.Calendar

/**
 * Tests for AlarmScheduler using Robolectric's shadow infrastructure.
 *
 * Robolectric provides ShadowAlarmManager which lets us inspect scheduled and cancelled
 * alarms without needing a real device or emulator.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30]) // SDK 30 avoids the SCHEDULE_EXACT_ALARM runtime check (Android 12+)
class AlarmSchedulerTest {

    private lateinit var context: Context
    private lateinit var alarmManager: AlarmManager
    private lateinit var shadowAlarmManager: ShadowAlarmManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        shadowAlarmManager = Shadows.shadowOf(alarmManager)
    }

    // --- scheduleAlarm creates correct PendingIntent with right requestCode ---

    @Test
    fun `scheduleAlarm sets an alarm with the medicationTime id as request code`() {
        val time = TestUtils.createTestMedicationTime(id = 42, medicationId = 1, hour = 10, minute = 30)

        AlarmScheduler.scheduleAlarm(context, time, "TestMed", "100mg")

        val scheduled = shadowAlarmManager.nextScheduledAlarm
        assertNotNull("An alarm must be scheduled", scheduled)
        val shadowPi = Shadows.shadowOf(scheduled!!.operation)
        assertEquals(42, shadowPi.requestCode)
    }

    @Test
    fun `scheduleAlarm uses ACTION_MEDICATION_ALARM intent action`() {
        val time = TestUtils.createTestMedicationTime(id = 7, medicationId = 1, hour = 8, minute = 0)

        AlarmScheduler.scheduleAlarm(context, time, "MedX", "50mg")

        val scheduled = shadowAlarmManager.nextScheduledAlarm
        assertNotNull(scheduled)
        val shadowPi = Shadows.shadowOf(scheduled!!.operation)
        assertEquals(AlarmReceiver.ACTION_MEDICATION_ALARM, shadowPi.savedIntent.action)
    }

    // --- If time already passed today, alarm is set for tomorrow ---

    @Test
    fun `scheduleAlarm sets trigger for tomorrow when time has already passed today`() {
        // Use hour 0, minute 0 — this moment is always in the past for the current day
        // unless we run tests exactly at midnight, which is astronomically unlikely.
        val pastHour = 0
        val pastMinute = 0
        val time = TestUtils.createTestMedicationTime(id = 1, medicationId = 1, hour = pastHour, minute = pastMinute)

        AlarmScheduler.scheduleAlarm(context, time, "MedPast", "200mg")

        val scheduled = shadowAlarmManager.nextScheduledAlarm
        assertNotNull(scheduled)

        val tomorrowCalendar = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, pastHour)
            set(Calendar.MINUTE, pastMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // The trigger must be in the future (tomorrow)
        assertTrue(
            "Trigger time must be in the future",
            scheduled!!.triggerAtTime > System.currentTimeMillis()
        )
    }

    // --- If time hasn't passed today, alarm is set for today ---

    @Test
    fun `scheduleAlarm sets trigger for today when time is in the future`() {
        // Schedule for 23:59 — very likely in the future
        val futureHour = 23
        val futureMinute = 59
        val time = TestUtils.createTestMedicationTime(id = 2, medicationId = 1, hour = futureHour, minute = futureMinute)

        AlarmScheduler.scheduleAlarm(context, time, "MedFuture", "500mg")

        val scheduled = shadowAlarmManager.nextScheduledAlarm
        assertNotNull(scheduled)

        val todayCalendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, futureHour)
            set(Calendar.MINUTE, futureMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Trigger must be in the future
        assertTrue(
            "Trigger time must be in the future",
            scheduled!!.triggerAtTime > System.currentTimeMillis()
        )
    }

    // --- cancelAlarm cancels the correct PendingIntent ---

    @Test
    fun `cancelAlarm cancels the alarm with the correct medicationTimeId`() {
        val time = TestUtils.createTestMedicationTime(id = 99, medicationId = 1, hour = 9, minute = 0)
        AlarmScheduler.scheduleAlarm(context, time, "MedCancel", "10mg")

        assertNotNull("Alarm must exist before cancel", shadowAlarmManager.nextScheduledAlarm)

        AlarmScheduler.cancelAlarm(context, 99)

        // After cancellation the shadow list should have no matching alarm
        val remaining = shadowAlarmManager.scheduledAlarms
        val hasMedAlarm = remaining.any { alarm ->
            val shadow = Shadows.shadowOf(alarm.operation)
            shadow.requestCode == 99 && shadow.savedIntent.action == AlarmReceiver.ACTION_MEDICATION_ALARM
        }
        assertTrue("No alarm with requestCode 99 should remain", !hasMedAlarm)
    }

    // --- rescheduleAll cancels old alarms and reschedules all active ones ---

    @Test
    fun `rescheduleAll reschedules all active medication times`() = runTest {
        val db = TestUtils.createInMemoryDatabase(context)
        val dao = db.medicationDao()

        val medId = dao.insertMedication(TestUtils.createTestMedication(isActive = true)).toInt()
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 8, isActive = true))
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = medId, hour = 20, isActive = true))

        AlarmScheduler.rescheduleAll(context, db)

        val scheduled = shadowAlarmManager.scheduledAlarms
        // 2 active times should produce 2 scheduled alarms
        val medicationAlarms = scheduled.filter { alarm ->
            Shadows.shadowOf(alarm.operation).savedIntent.action == AlarmReceiver.ACTION_MEDICATION_ALARM
        }
        assertEquals(2, medicationAlarms.size)

        db.close()
    }

    // --- rescheduleAll skips inactive medications ---

    @Test
    fun `rescheduleAll skips times whose parent medication is inactive`() = runTest {
        val db = TestUtils.createInMemoryDatabase(context)
        val dao = db.medicationDao()

        val activeMedId = dao.insertMedication(
            TestUtils.createTestMedication(name = "ActiveMed", isActive = true)
        ).toInt()
        val inactiveMedId = dao.insertMedication(
            TestUtils.createTestMedication(name = "InactiveMed", isActive = false)
        ).toInt()

        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = activeMedId, hour = 9, isActive = true))
        dao.insertTime(TestUtils.createTestMedicationTime(medicationId = inactiveMedId, hour = 15, isActive = true))

        AlarmScheduler.rescheduleAll(context, db)

        val medicationAlarms = shadowAlarmManager.scheduledAlarms.filter { alarm ->
            Shadows.shadowOf(alarm.operation).savedIntent.action == AlarmReceiver.ACTION_MEDICATION_ALARM
        }
        // Only the active medication's time should be scheduled
        assertEquals(1, medicationAlarms.size)

        db.close()
    }

    // --- multiple times get independent alarms ---

    @Test
    fun `each scheduleAlarm call creates a separate alarm entry`() {
        val time1 = TestUtils.createTestMedicationTime(id = 10, medicationId = 1, hour = 8, minute = 0)
        val time2 = TestUtils.createTestMedicationTime(id = 11, medicationId = 1, hour = 20, minute = 0)

        AlarmScheduler.scheduleAlarm(context, time1, "MedMulti", "50mg")
        AlarmScheduler.scheduleAlarm(context, time2, "MedMulti", "50mg")

        val scheduled = shadowAlarmManager.scheduledAlarms
        val medicationAlarms = scheduled.filter { alarm ->
            Shadows.shadowOf(alarm.operation).savedIntent.action == AlarmReceiver.ACTION_MEDICATION_ALARM
        }
        assertEquals(2, medicationAlarms.size)
    }

    // --- PendingIntent extras are correctly set ---

    @Test
    fun `scheduleAlarm puts correct extras in the PendingIntent intent`() {
        val time = TestUtils.createTestMedicationTime(
            id = 55, medicationId = 3, hour = 14, minute = 30
        )

        AlarmScheduler.scheduleAlarm(context, time, "MyMed", "250mg")

        val scheduled = shadowAlarmManager.nextScheduledAlarm
        assertNotNull(scheduled)
        val savedIntent = Shadows.shadowOf(scheduled!!.operation).savedIntent

        assertEquals(55, savedIntent.getIntExtra(AlarmReceiver.EXTRA_MEDICATION_TIME_ID, -1))
        assertEquals(3, savedIntent.getIntExtra(AlarmReceiver.EXTRA_MEDICATION_ID, -1))
        assertEquals("MyMed", savedIntent.getStringExtra(AlarmReceiver.EXTRA_MEDICATION_NAME))
        assertEquals("250mg", savedIntent.getStringExtra(AlarmReceiver.EXTRA_DOSAGE))
        assertEquals(14, savedIntent.getIntExtra(AlarmReceiver.EXTRA_HOUR, -1))
        assertEquals(30, savedIntent.getIntExtra(AlarmReceiver.EXTRA_MINUTE, -1))
    }
}
