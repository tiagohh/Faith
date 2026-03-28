package com.faith.medicamentos.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.faith.medicamentos.data.MedicationDatabase
import com.faith.medicamentos.data.MedicationTime
import java.util.Calendar

object AlarmScheduler {

    private const val TAG = "AlarmScheduler"

    /**
     * Schedules (or reschedules) a daily alarm for the given MedicationTime.
     * Uses setAlarmClock() for maximum reliability through Doze mode.
     */
    fun scheduleAlarm(
        context: Context,
        medicationTime: MedicationTime,
        medicationName: String,
        dosage: String
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        // Check if we can schedule exact alarms on Android 12+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!alarmManager.canScheduleExactAlarms()) {
                Log.w(TAG, "Cannot schedule exact alarms — permission not granted yet")
                return
            }
        }

        val pendingIntent = buildPendingIntent(context, medicationTime, medicationName, dosage)

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, medicationTime.hour)
            set(Calendar.MINUTE, medicationTime.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            // If the time has already passed today, schedule for tomorrow
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val triggerAtMillis = calendar.timeInMillis

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(
                    triggerAtMillis,
                    pendingIntent
                )
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
            Log.d(TAG, "Alarm scheduled for $medicationName at ${medicationTime.hour}:${medicationTime.minute}, trigger=$triggerAtMillis")
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException scheduling alarm: ${e.message}")
        }
    }

    /**
     * Cancels a previously scheduled alarm by its medicationTime id.
     */
    fun cancelAlarm(context: Context, medicationTimeId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_MEDICATION_ALARM
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            medicationTimeId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        Log.d(TAG, "Alarm cancelled for medicationTimeId=$medicationTimeId")
    }

    /**
     * Reschedules the alarm for the next day after it fires.
     * Called from AlarmReceiver after showing notification.
     */
    fun rescheduleForNextDay(
        context: Context,
        medicationTime: MedicationTime,
        medicationName: String,
        dosage: String
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!alarmManager.canScheduleExactAlarms()) {
                Log.w(TAG, "Cannot reschedule exact alarms — permission not granted")
                return
            }
        }

        val pendingIntent = buildPendingIntent(context, medicationTime, medicationName, dosage)

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, medicationTime.hour)
            set(Calendar.MINUTE, medicationTime.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
        }

        val triggerAtMillis = calendar.timeInMillis

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, pendingIntent)
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
            Log.d(TAG, "Alarm rescheduled for next day: $medicationName at ${medicationTime.hour}:${medicationTime.minute}")
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException rescheduling alarm: ${e.message}")
        }
    }

    /**
     * Cancels all existing alarms and reschedules all active MedicationTimes from the DB.
     * Used on boot and when bulk changes occur.
     */
    suspend fun rescheduleAll(context: Context, db: MedicationDatabase) {
        val dao = db.medicationDao()
        val activeTimes = dao.getAllActiveTimes()
        activeTimes.forEach { time ->
            cancelAlarm(context, time.id)
        }
        activeTimes.forEach { time ->
            val medication = dao.getMedicationById(time.medicationId)
            if (medication != null && medication.isActive) {
                scheduleAlarm(context, time, medication.name, medication.dosage)
            }
        }
        Log.d(TAG, "Rescheduled ${activeTimes.size} alarms")
    }

    private fun buildPendingIntent(
        context: Context,
        medicationTime: MedicationTime,
        medicationName: String,
        dosage: String
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_MEDICATION_ALARM
            putExtra(AlarmReceiver.EXTRA_MEDICATION_TIME_ID, medicationTime.id)
            putExtra(AlarmReceiver.EXTRA_MEDICATION_ID, medicationTime.medicationId)
            putExtra(AlarmReceiver.EXTRA_MEDICATION_NAME, medicationName)
            putExtra(AlarmReceiver.EXTRA_DOSAGE, dosage)
            putExtra(AlarmReceiver.EXTRA_HOUR, medicationTime.hour)
            putExtra(AlarmReceiver.EXTRA_MINUTE, medicationTime.minute)
        }
        return PendingIntent.getBroadcast(
            context,
            medicationTime.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
