package com.faith.medicamentos.alarm

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.faith.medicamentos.data.MedicationTime
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Calendar

/**
 * Teste de fogo real: agenda um alarme para daqui ~2 minutos no dispositivo real.
 * O teste passa imediatamente — a confirmação é visual: a notificação deve aparecer.
 */
@RunWith(AndroidJUnit4::class)
class AlarmLiveFireTest {

    @Test
    fun agendaAlarmeParaDaquiDoisMinutos() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val cal = Calendar.getInstance().apply {
            add(Calendar.MINUTE, 2)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)

        Log.i("AlarmLiveFireTest", ">>> ALARME AGENDADO PARA $hour:${minute.toString().padStart(2,'0')} <<<")

        val time = MedicationTime(
            id = 8888,
            medicationId = 1,
            hour = hour,
            minute = minute
        )

        AlarmScheduler.scheduleAlarm(
            context, time,
            medicationName = "TESTE ALARME",
            dosage = "FOGO REAL"
        )

        // Verifica que o PendingIntent foi registrado no AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_MEDICATION_ALARM
        }
        val pending = PendingIntent.getBroadcast(
            context, 8888, intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )

        assertNotNull("Alarme deve estar registrado no AlarmManager", pending)

        Log.i("AlarmLiveFireTest", ">>> AGUARDE A NOTIFICAÇÃO EM ~2 MINUTOS (${hour}:${minute.toString().padStart(2,'0')}) <<<")
    }
}
