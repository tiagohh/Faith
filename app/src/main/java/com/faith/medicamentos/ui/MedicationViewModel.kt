package com.faith.medicamentos.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.faith.medicamentos.alarm.AlarmScheduler
import com.faith.medicamentos.data.Medication
import com.faith.medicamentos.data.MedicationDatabase
import com.faith.medicamentos.data.MedicationTime
import com.faith.medicamentos.data.MedicationWithTimes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MedicationViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val db = MedicationDatabase.getDatabase(context)
    private val dao = db.medicationDao()

    val medicationsWithTimes: StateFlow<List<MedicationWithTimes>> =
        dao.getAllActiveTimesWithMedication()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    init {
        // Garante que todos os alarmes ativos estão agendados ao abrir o app.
        // Necessário após install fresco: os remédios pré-populados não têm alarmes
        // até o próximo reboot. rescheduleAll() é idempotente (cancela e reagenda).
        viewModelScope.launch {
            AlarmScheduler.rescheduleAll(context, db)
        }
    }

    /**
     * Inserts a new medication along with its scheduled times, then schedules alarms.
     */
    fun addMedication(medication: Medication, times: List<Pair<Int, Int>>) {
        viewModelScope.launch {
            val medicationId = dao.insertMedication(medication).toInt()
            times.forEach { (hour, minute) ->
                val time = MedicationTime(
                    medicationId = medicationId,
                    hour = hour,
                    minute = minute
                )
                val timeId = dao.insertTime(time).toInt()
                val savedTime = time.copy(id = timeId)
                AlarmScheduler.scheduleAlarm(context, savedTime, medication.name, medication.dosage)
            }
        }
    }

    /**
     * Updates an existing medication. Cancels old alarms and reschedules.
     */
    fun updateMedication(medication: Medication, newTimes: List<Pair<Int, Int>>?) {
        viewModelScope.launch {
            dao.updateMedication(medication)

            if (newTimes != null) {
                // Cancel existing alarms and remove old times
                val existingTimes = dao.getAllActiveTimes()
                    .filter { it.medicationId == medication.id }
                existingTimes.forEach { time ->
                    AlarmScheduler.cancelAlarm(context, time.id)
                }
                dao.deleteTimesForMedication(medication.id)

                // Insert new times and schedule alarms
                newTimes.forEach { (hour, minute) ->
                    val time = MedicationTime(
                        medicationId = medication.id,
                        hour = hour,
                        minute = minute
                    )
                    val timeId = dao.insertTime(time).toInt()
                    val savedTime = time.copy(id = timeId)
                    AlarmScheduler.scheduleAlarm(context, savedTime, medication.name, medication.dosage)
                }
            }
        }
    }

    /**
     * Deletes a medication and cancels all its alarms (cascade delete handles DB times).
     */
    fun deleteMedication(medication: Medication) {
        viewModelScope.launch {
            // Cancel all alarms for this medication before deleting
            val times = dao.getAllActiveTimes().filter { it.medicationId == medication.id }
            times.forEach { time ->
                AlarmScheduler.cancelAlarm(context, time.id)
            }
            dao.deleteMedication(medication)
        }
    }

    /**
     * Deletes a single scheduled time and cancels its alarm.
     */
    fun deleteTime(medicationTime: MedicationTime) {
        viewModelScope.launch {
            AlarmScheduler.cancelAlarm(context, medicationTime.id)
            dao.deleteTime(medicationTime)
        }
    }

    /**
     * Toggles a medication's active state, rescheduling or cancelling alarms accordingly.
     */
    fun toggleMedication(medication: Medication) {
        viewModelScope.launch {
            val updated = medication.copy(isActive = !medication.isActive)
            dao.updateMedication(updated)

            val times = dao.getAllActiveTimes().filter { it.medicationId == medication.id }
            if (updated.isActive) {
                times.forEach { time ->
                    AlarmScheduler.scheduleAlarm(context, time, medication.name, medication.dosage)
                }
            } else {
                times.forEach { time ->
                    AlarmScheduler.cancelAlarm(context, time.id)
                }
            }
        }
    }

    /**
     * Adds a new time to an existing medication.
     */
    fun addTimeToMedication(medication: Medication, hour: Int, minute: Int) {
        viewModelScope.launch {
            val time = MedicationTime(
                medicationId = medication.id,
                hour = hour,
                minute = minute
            )
            val timeId = dao.insertTime(time).toInt()
            val savedTime = time.copy(id = timeId)
            AlarmScheduler.scheduleAlarm(context, savedTime, medication.name, medication.dosage)
        }
    }
}
