package com.faith.medicamentos.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [Medication::class, MedicationTime::class],
    version = 1,
    exportSchema = false
)
abstract class MedicationDatabase : RoomDatabase() {

    abstract fun medicationDao(): MedicationDao

    companion object {
        @Volatile
        private var INSTANCE: MedicationDatabase? = null

        fun getDatabase(context: Context): MedicationDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): MedicationDatabase {
            return Room.databaseBuilder(
                appContext,
                MedicationDatabase::class.java,
                "medication_database"
            )
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Run prepopulation after the database is fully built.
                        // Use a coroutine that fetches the already-assigned INSTANCE.
                        CoroutineScope(Dispatchers.IO).launch {
                            // At this point INSTANCE has been set by buildDatabase caller
                            val database = getDatabase(appContext)
                            prepopulate(database.medicationDao())
                        }
                    }
                })
                .build()
        }

        private suspend fun prepopulate(dao: MedicationDao) {
            // 1. Axetilcefuroxima 500mg — every 12h for 7 days
            val id1 = dao.insertMedication(
                Medication(
                    name = "Axetilcefuroxima",
                    dosage = "500mg",
                    instructions = "1 cp a cada 12h por 7 dias",
                    isAsNeeded = false,
                    isActive = true
                )
            ).toInt()
            dao.insertTimes(listOf(
                MedicationTime(medicationId = id1, hour = 8, minute = 0),
                MedicationTime(medicationId = id1, hour = 20, minute = 0)
            ))

            // 2. Metronidazol 250mg — every 8h for 7 days
            val id2 = dao.insertMedication(
                Medication(
                    name = "Metronidazol",
                    dosage = "250mg",
                    instructions = "2 cp a cada 8h por 7 dias",
                    isAsNeeded = false,
                    isActive = true
                )
            ).toInt()
            dao.insertTimes(listOf(
                MedicationTime(medicationId = id2, hour = 8, minute = 0),
                MedicationTime(medicationId = id2, hour = 16, minute = 0),
                MedicationTime(medicationId = id2, hour = 0, minute = 0)
            ))

            // 3. Dipirona 1g — every 6h if pain (se necessário)
            val id3 = dao.insertMedication(
                Medication(
                    name = "Dipirona",
                    dosage = "1g",
                    instructions = "1 cp a cada 6h se dor",
                    isAsNeeded = true,
                    isActive = true
                )
            ).toInt()
            dao.insertTimes(listOf(
                MedicationTime(medicationId = id3, hour = 8, minute = 0),
                MedicationTime(medicationId = id3, hour = 14, minute = 0),
                MedicationTime(medicationId = id3, hour = 20, minute = 0),
                MedicationTime(medicationId = id3, hour = 2, minute = 0)
            ))

            // 4. Cetoprofeno 100mg — every 12h for 5 days
            val id4 = dao.insertMedication(
                Medication(
                    name = "Cetoprofeno",
                    dosage = "100mg",
                    instructions = "1 cp a cada 12h por 5 dias",
                    isAsNeeded = false,
                    isActive = true
                )
            ).toInt()
            dao.insertTimes(listOf(
                MedicationTime(medicationId = id4, hour = 8, minute = 0),
                MedicationTime(medicationId = id4, hour = 20, minute = 0)
            ))

            // 5. Luftal Max 125mg — every 8h
            val id5 = dao.insertMedication(
                Medication(
                    name = "Luftal Max",
                    dosage = "125mg",
                    instructions = "1 cp a cada 8h",
                    isAsNeeded = false,
                    isActive = true
                )
            ).toInt()
            dao.insertTimes(listOf(
                MedicationTime(medicationId = id5, hour = 8, minute = 0),
                MedicationTime(medicationId = id5, hour = 16, minute = 0),
                MedicationTime(medicationId = id5, hour = 0, minute = 0)
            ))

            // 6. Pantoprazol 40mg — fasting for 28 days
            val id6 = dao.insertMedication(
                Medication(
                    name = "Pantoprazol",
                    dosage = "40mg",
                    instructions = "1 cp em jejum por 28 dias",
                    isAsNeeded = false,
                    isActive = true
                )
            ).toInt()
            dao.insertTimes(listOf(
                MedicationTime(medicationId = id6, hour = 7, minute = 0)
            ))
        }
    }
}
