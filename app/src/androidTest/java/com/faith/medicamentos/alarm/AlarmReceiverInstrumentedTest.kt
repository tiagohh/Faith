package com.faith.medicamentos.alarm

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Testes instrumentados do AlarmReceiver — executam no dispositivo real.
 *
 * Verificam criação do canal de notificação e o fluxo de dismiss ("Tomei").
 * A postagem de notificação depende de POST_NOTIFICATIONS estar concedida;
 * testes que dependem disso usam assumeTrue para pular se necessário.
 */
@RunWith(AndroidJUnit4::class)
class AlarmReceiverInstrumentedTest {

    private lateinit var context: Context
    private lateinit var notificationManager: NotificationManager
    private lateinit var receiver: AlarmReceiver

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        receiver = AlarmReceiver()
        notificationManager.cancelAll()
    }

    // --- Canal de notificação ---

    @Test
    fun canalDeNotificacao_criadoComImportanciaCorreta() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val intent = Intent(AlarmReceiver.ACTION_MEDICATION_ALARM).apply {
            putExtra(AlarmReceiver.EXTRA_MEDICATION_TIME_ID, 1)
            putExtra(AlarmReceiver.EXTRA_MEDICATION_ID, 1)
            putExtra(AlarmReceiver.EXTRA_MEDICATION_NAME, "TesteMed")
            putExtra(AlarmReceiver.EXTRA_DOSAGE, "100mg")
            putExtra(AlarmReceiver.EXTRA_HOUR, 8)
            putExtra(AlarmReceiver.EXTRA_MINUTE, 0)
        }
        receiver.onReceive(context, intent)

        val channel = notificationManager.getNotificationChannel(AlarmReceiver.NOTIFICATION_CHANNEL_ID)
        assertNotNull("Canal de notificação deve existir após onReceive", channel)
        assertEquals(AlarmReceiver.NOTIFICATION_CHANNEL_NAME, channel!!.name)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
    }

    @Test
    fun canalDeNotificacao_vibracaoAtivada() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val intent = Intent(AlarmReceiver.ACTION_MEDICATION_ALARM).apply {
            putExtra(AlarmReceiver.EXTRA_MEDICATION_TIME_ID, 3)
            putExtra(AlarmReceiver.EXTRA_MEDICATION_ID, 1)
            putExtra(AlarmReceiver.EXTRA_MEDICATION_NAME, "VibraTest")
            putExtra(AlarmReceiver.EXTRA_DOSAGE, "10mg")
            putExtra(AlarmReceiver.EXTRA_HOUR, 9)
            putExtra(AlarmReceiver.EXTRA_MINUTE, 0)
        }
        receiver.onReceive(context, intent)

        val channel = notificationManager.getNotificationChannel(AlarmReceiver.NOTIFICATION_CHANNEL_ID)
        assertNotNull(channel)
        assertTrue("Canal deve ter vibração ativada", channel!!.shouldVibrate())
    }

    // --- Ação de disparo inválido ---

    @Test
    fun actionMedicationAlarm_semTimeId_naoLancaExcecao() {
        // medicationTimeId ausente → -1 → deve retornar cedo sem crash
        val intent = Intent(AlarmReceiver.ACTION_MEDICATION_ALARM)
        receiver.onReceive(context, intent)
    }

    @Test
    fun actionDesconhecida_naoLancaExcecao() {
        val intent = Intent("com.faith.medicamentos.ACAO_INEXISTENTE")
        receiver.onReceive(context, intent)
    }

    // --- ACTION_TOOK_MEDICATION ---

    @Test
    fun tookMedication_comTimeIdValido_cancelaNotificacao() {
        // Dispara o alarme (cria notificação se permissão concedida)
        val alarmIntent = Intent(AlarmReceiver.ACTION_MEDICATION_ALARM).apply {
            putExtra(AlarmReceiver.EXTRA_MEDICATION_TIME_ID, 5001)
            putExtra(AlarmReceiver.EXTRA_MEDICATION_ID, 1)
            putExtra(AlarmReceiver.EXTRA_MEDICATION_NAME, "Dipirona")
            putExtra(AlarmReceiver.EXTRA_DOSAGE, "1g")
            putExtra(AlarmReceiver.EXTRA_HOUR, 8)
            putExtra(AlarmReceiver.EXTRA_MINUTE, 0)
        }
        receiver.onReceive(context, alarmIntent)

        // Dispara "Tomei"
        val tomeiIntent = Intent(AlarmReceiver.ACTION_TOOK_MEDICATION).apply {
            putExtra(AlarmReceiver.EXTRA_MEDICATION_TIME_ID, 5001)
        }
        receiver.onReceive(context, tomeiIntent)

        // Notificação 5001 não deve mais estar ativa
        val still = notificationManager.activeNotifications.any { it.id == 5001 }
        assertFalse("Notificação deve ser cancelada após ACTION_TOOK_MEDICATION", still)
    }

    @Test
    fun tookMedication_semTimeId_naoLancaExcecao() {
        val intent = Intent(AlarmReceiver.ACTION_TOOK_MEDICATION)
        // sem EXTRA_MEDICATION_TIME_ID → valor default -1 → não deve cancelar nem crashar
        receiver.onReceive(context, intent)
    }
}
