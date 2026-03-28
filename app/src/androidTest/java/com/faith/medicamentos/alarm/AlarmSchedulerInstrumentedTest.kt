package com.faith.medicamentos.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.faith.medicamentos.data.Medication
import com.faith.medicamentos.data.MedicationDatabase
import com.faith.medicamentos.data.MedicationTime
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Testes instrumentados do AlarmScheduler — executam no dispositivo real.
 *
 * Verificam que o AlarmManager real do Android registra e cancela PendingIntents
 * corretamente. A técnica usada é FLAG_NO_CREATE: se o PendingIntent já existe
 * no sistema, retorna não-nulo; caso contrário, retorna null.
 */
@RunWith(AndroidJUnit4::class)
class AlarmSchedulerInstrumentedTest {

    private lateinit var context: Context
    private lateinit var alarmManager: AlarmManager
    private lateinit var db: MedicationDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        db = Room.inMemoryDatabaseBuilder(context, MedicationDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    // --- Helpers ---

    private fun canScheduleExact(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    /**
     * Verifica se um PendingIntent com o requestCode dado existe no AlarmManager.
     * FLAG_NO_CREATE retorna null se não existir — não cria um novo.
     */
    private fun getPendingIntentIfExists(timeId: Int): PendingIntent? {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_MEDICATION_ALARM
        }
        return PendingIntent.getBroadcast(
            context,
            timeId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // --- Permissão ---

    @Test
    fun canScheduleExactAlarms_estaConceditaNoDispositivo() {
        assumeTrue("Teste apenas para Android 12+", Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        assertTrue(
            "SCHEDULE_EXACT_ALARM deve estar concedida. " +
                "Vá em Configurações > Apps > MedicamentosApp > Alarmes e ative.",
            alarmManager.canScheduleExactAlarms()
        )
    }

    // --- scheduleAlarm ---

    @Test
    fun scheduleAlarm_criaPendingIntentNoAlarmManager() {
        assumeTrue("Requer permissão de alarme exato", canScheduleExact())

        val time = MedicationTime(id = 9001, medicationId = 1, hour = 8, minute = 0)
        AlarmScheduler.scheduleAlarm(context, time, "TesteMed", "100mg")

        assertNotNull(
            "PendingIntent deve existir no AlarmManager após scheduleAlarm()",
            getPendingIntentIfExists(9001)
        )

        AlarmScheduler.cancelAlarm(context, 9001)
    }

    @Test
    fun scheduleAlarm_horarioPassado_agendaParaAmanha() {
        assumeTrue("Requer permissão de alarme exato", canScheduleExact())

        // hora 00:01 — se já passou hoje, deve ser agendado para amanhã
        val time = MedicationTime(id = 9003, medicationId = 1, hour = 0, minute = 1)
        AlarmScheduler.scheduleAlarm(context, time, "MidnightMed", "50mg")

        assertNotNull(
            "PendingIntent deve existir mesmo para horário passado (agendado para amanhã)",
            getPendingIntentIfExists(9003)
        )

        AlarmScheduler.cancelAlarm(context, 9003)
    }

    @Test
    fun scheduleAlarm_multiplosHorariosTemPendingIntentsDistintos() {
        assumeTrue("Requer permissão de alarme exato", canScheduleExact())

        val time1 = MedicationTime(id = 9010, medicationId = 1, hour = 8, minute = 0)
        val time2 = MedicationTime(id = 9011, medicationId = 1, hour = 20, minute = 0)
        val time3 = MedicationTime(id = 9012, medicationId = 2, hour = 16, minute = 0)

        AlarmScheduler.scheduleAlarm(context, time1, "Med1", "100mg")
        AlarmScheduler.scheduleAlarm(context, time2, "Med1", "100mg")
        AlarmScheduler.scheduleAlarm(context, time3, "Med2", "250mg")

        assertNotNull(getPendingIntentIfExists(9010))
        assertNotNull(getPendingIntentIfExists(9011))
        assertNotNull(getPendingIntentIfExists(9012))

        AlarmScheduler.cancelAlarm(context, 9010)
        AlarmScheduler.cancelAlarm(context, 9011)
        AlarmScheduler.cancelAlarm(context, 9012)
    }

    // --- cancelAlarm ---

    @Test
    fun cancelAlarm_removePendingIntentDoAlarmManager() {
        assumeTrue("Requer permissão de alarme exato", canScheduleExact())

        val time = MedicationTime(id = 9002, medicationId = 1, hour = 9, minute = 30)
        AlarmScheduler.scheduleAlarm(context, time, "CancelTest", "50mg")
        assertNotNull("Pré-condição: alarme deve estar agendado", getPendingIntentIfExists(9002))

        AlarmScheduler.cancelAlarm(context, 9002)

        assertNull(
            "PendingIntent deve ser nulo após cancelAlarm()",
            getPendingIntentIfExists(9002)
        )
    }

    @Test
    fun cancelAlarm_semAlarmeAgendado_naoLancaExcecao() {
        // cancelar um id que nunca foi agendado não deve lançar exceção
        AlarmScheduler.cancelAlarm(context, 99999)
    }

    // --- rescheduleForNextDay ---

    @Test
    fun rescheduleForNextDay_mantemPendingIntentValido() {
        assumeTrue("Requer permissão de alarme exato", canScheduleExact())

        val time = MedicationTime(id = 9020, medicationId = 1, hour = 7, minute = 0)
        AlarmScheduler.scheduleAlarm(context, time, "Pantoprazol", "40mg")

        AlarmScheduler.rescheduleForNextDay(context, time, "Pantoprazol", "40mg")

        assertNotNull(
            "PendingIntent deve persistir após rescheduleForNextDay()",
            getPendingIntentIfExists(9020)
        )

        AlarmScheduler.cancelAlarm(context, 9020)
    }

    // --- rescheduleAll ---

    @Test
    fun rescheduleAll_agendaTodosOsHorariosAtivosDoDb() = runTest {
        assumeTrue("Requer permissão de alarme exato", canScheduleExact())

        val dao = db.medicationDao()
        val medId = dao.insertMedication(
            Medication(name = "RescheduleTest", dosage = "10mg", instructions = "", isActive = true)
        ).toInt()
        val timeId1 = dao.insertTime(MedicationTime(medicationId = medId, hour = 8, minute = 0)).toInt()
        val timeId2 = dao.insertTime(MedicationTime(medicationId = medId, hour = 20, minute = 0)).toInt()

        AlarmScheduler.rescheduleAll(context, db)

        assertNotNull(
            "Alarme das 08:00 deve estar agendado após rescheduleAll",
            getPendingIntentIfExists(timeId1)
        )
        assertNotNull(
            "Alarme das 20:00 deve estar agendado após rescheduleAll",
            getPendingIntentIfExists(timeId2)
        )

        AlarmScheduler.cancelAlarm(context, timeId1)
        AlarmScheduler.cancelAlarm(context, timeId2)
    }

    @Test
    fun rescheduleAll_naoAgendaHorariosDeMedicamentosInativos() = runTest {
        assumeTrue("Requer permissão de alarme exato", canScheduleExact())

        val dao = db.medicationDao()
        val medId = dao.insertMedication(
            Medication(name = "InativoTest", dosage = "10mg", instructions = "", isActive = false)
        ).toInt()
        val timeId = dao.insertTime(MedicationTime(medicationId = medId, hour = 10, minute = 0)).toInt()

        AlarmScheduler.rescheduleAll(context, db)

        assertNull(
            "Alarme não deve ser agendado para medicamento inativo",
            getPendingIntentIfExists(timeId)
        )
    }

    @Test
    fun rescheduleAll_comDbVazio_naoLancaExcecao() = runTest {
        // banco vazio — não deve lançar exceção
        AlarmScheduler.rescheduleAll(context, db)
    }

    @Test
    fun rescheduleAll_seisMedicamentosCompletos_todosAgendados() = runTest {
        assumeTrue("Requer permissão de alarme exato", canScheduleExact())

        val dao = db.medicationDao()

        // Replica a pré-carga real do app
        val id1 = dao.insertMedication(Medication(name = "Axetilcefuroxima", dosage = "500mg", instructions = "", isActive = true)).toInt()
        val id2 = dao.insertMedication(Medication(name = "Metronidazol", dosage = "250mg", instructions = "", isActive = true)).toInt()
        val id3 = dao.insertMedication(Medication(name = "Dipirona", dosage = "1g", instructions = "", isAsNeeded = true, isActive = true)).toInt()
        val id4 = dao.insertMedication(Medication(name = "Cetoprofeno", dosage = "100mg", instructions = "", isActive = true)).toInt()
        val id5 = dao.insertMedication(Medication(name = "Luftal Max", dosage = "125mg", instructions = "", isActive = true)).toInt()
        val id6 = dao.insertMedication(Medication(name = "Pantoprazol", dosage = "40mg", instructions = "", isActive = true)).toInt()

        val allTimeIds = mutableListOf<Int>()
        for ((medId, slots) in listOf(
            id1 to listOf(8 to 0, 20 to 0),
            id2 to listOf(8 to 0, 16 to 0, 0 to 0),
            id3 to listOf(8 to 0, 14 to 0, 20 to 0, 2 to 0),
            id4 to listOf(8 to 0, 20 to 0),
            id5 to listOf(8 to 0, 16 to 0, 0 to 0),
            id6 to listOf(7 to 0)
        )) {
            for ((h, m) in slots) {
                allTimeIds += dao.insertTime(MedicationTime(medicationId = medId, hour = h, minute = m)).toInt()
            }
        }

        AlarmScheduler.rescheduleAll(context, db)

        // Todos os 15 horários devem estar agendados
        val notScheduled = allTimeIds.filter { getPendingIntentIfExists(it) == null }
        assertTrue(
            "Os seguintes timeIds não foram agendados: $notScheduled",
            notScheduled.isEmpty()
        )

        allTimeIds.forEach { AlarmScheduler.cancelAlarm(context, it) }
    }
}
