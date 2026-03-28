package com.faith.medicamentos.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.faith.medicamentos.R
import com.faith.medicamentos.data.MedicationDatabase
import com.faith.medicamentos.data.MedicationTime
import com.faith.medicamentos.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_MEDICATION_ALARM = "com.faith.medicamentos.MEDICATION_ALARM"
        const val ACTION_TOOK_MEDICATION = "com.faith.medicamentos.TOOK_MEDICATION"
        const val EXTRA_MEDICATION_TIME_ID = "medication_time_id"
        const val EXTRA_MEDICATION_ID = "medication_id"
        const val EXTRA_MEDICATION_NAME = "medication_name"
        const val EXTRA_DOSAGE = "dosage"
        const val EXTRA_HOUR = "hour"
        const val EXTRA_MINUTE = "minute"
        const val NOTIFICATION_CHANNEL_ID = "MEDICATION_CHANNEL"
        const val NOTIFICATION_CHANNEL_NAME = "Lembretes de Medicamentos"
        private const val TAG = "AlarmReceiver"
        private const val WAKELOCK_TIMEOUT = 10_000L
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "onReceive: action=${intent.action}")

        // Acquire WakeLock to ensure work completes even if device tries to sleep
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "MedicamentosApp::AlarmWakeLock"
        )
        wakeLock.acquire(WAKELOCK_TIMEOUT)

        try {
            when (intent.action) {
                ACTION_MEDICATION_ALARM -> handleAlarm(context, intent)
                ACTION_TOOK_MEDICATION -> handleTookMedication(context, intent)
            }
        } finally {
            if (wakeLock.isHeld) {
                wakeLock.release()
            }
        }
    }

    private fun handleAlarm(context: Context, intent: Intent) {
        val medicationTimeId = intent.getIntExtra(EXTRA_MEDICATION_TIME_ID, -1)
        val medicationName = intent.getStringExtra(EXTRA_MEDICATION_NAME) ?: "Medicamento"
        val dosage = intent.getStringExtra(EXTRA_DOSAGE) ?: ""
        val hour = intent.getIntExtra(EXTRA_HOUR, 0)
        val minute = intent.getIntExtra(EXTRA_MINUTE, 0)
        val medicationId = intent.getIntExtra(EXTRA_MEDICATION_ID, -1)

        if (medicationTimeId == -1) {
            Log.e(TAG, "Invalid medicationTimeId")
            return
        }

        createNotificationChannel(context)
        showNotification(context, medicationTimeId, medicationName, dosage, hour, minute)

        // Reschedule for tomorrow since setAlarmClock is one-shot
        val medicationTime = MedicationTime(
            id = medicationTimeId,
            medicationId = medicationId,
            hour = hour,
            minute = minute,
            isActive = true
        )

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = MedicationDatabase.getDatabase(context)
                val medication = db.medicationDao().getMedicationById(medicationId)
                if (medication != null && medication.isActive) {
                    AlarmScheduler.rescheduleForNextDay(
                        context,
                        medicationTime,
                        medication.name,
                        medication.dosage
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error rescheduling alarm: ${e.message}")
                // Fallback: reschedule with the data from the intent
                AlarmScheduler.rescheduleForNextDay(context, medicationTime, medicationName, dosage)
            }
        }
    }

    private fun handleTookMedication(context: Context, intent: Intent) {
        val medicationTimeId = intent.getIntExtra(EXTRA_MEDICATION_TIME_ID, -1)
        if (medicationTimeId != -1) {
            NotificationManagerCompat.from(context).cancel(medicationTimeId)
            Log.d(TAG, "Dismissed notification for medicationTimeId=$medicationTimeId")
        }
    }

    private fun showNotification(
        context: Context,
        medicationTimeId: Int,
        medicationName: String,
        dosage: String,
        hour: Int,
        minute: Int
    ) {
        val timeString = String.format("%02d:%02d", hour, minute)

        // Intent to open the app
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            medicationTimeId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // "Tomei" (took it) dismiss action
        val tomeiIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TOOK_MEDICATION
            putExtra(EXTRA_MEDICATION_TIME_ID, medicationTimeId)
        }
        val tomeiPendingIntent = PendingIntent.getBroadcast(
            context,
            medicationTimeId + 10_000,
            tomeiIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)

        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_medication)
            .setContentTitle("Hora do remédio! - $timeString")
            .setContentText("$medicationName $dosage")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Tome $medicationName $dosage agora.")
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(defaultSoundUri)
            .setVibrate(longArrayOf(0, 500, 200, 500, 200, 500))
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                R.drawable.ic_medication,
                "Tomei",
                tomeiPendingIntent
            )
            .setFullScreenIntent(openAppPendingIntent, true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(medicationTimeId, notification)
            Log.d(TAG, "Notification shown for $medicationName at $timeString")
        } catch (e: SecurityException) {
            Log.e(TAG, "Cannot post notification — POST_NOTIFICATIONS permission missing: ${e.message}")
        }
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val alarmSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()

            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                NOTIFICATION_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificações de lembrete para tomar medicamentos"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 500)
                setSound(alarmSoundUri, audioAttributes)
                setBypassDnd(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
