package com.faith.medicamentos.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.faith.medicamentos.data.MedicationDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            Log.d(TAG, "Boot completed — rescheduling all alarms")

            // Use goAsync() to give the coroutine time to finish before the receiver is killed
            val pendingResult = goAsync()

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = MedicationDatabase.getDatabase(context)
                    AlarmScheduler.rescheduleAll(context, db)
                    Log.d(TAG, "All alarms rescheduled after boot")
                } catch (e: Exception) {
                    Log.e(TAG, "Error rescheduling alarms after boot: ${e.message}")
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
