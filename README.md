[Veja a documentação em português](README-PTBR.md)

---

# MedicamentosApp

A personal Android medication reminder app built during a real medical emergency. Fires reliable alarms even in Doze mode, works fully offline, and requires no account or internet connection.

## Features

- Pre-loaded with 6 medications from a real prescription
- Reliable alarms using `AlarmManager.setAlarmClock()` — bypasses Android Doze mode
- Alarms survive device reboots (`BootReceiver`)
- Alarms scheduled automatically on every app open (no reboot needed after fresh install)
- Add, remove, and toggle medications and time slots
- "Took it" action dismisses notification directly from the lock screen
- Fully offline — no telemetry, no network, no accounts

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Database | Room 2.6.1 (SQLite) |
| Alarms | AlarmManager.setAlarmClock() |
| Async | Coroutines + Flow |
| ViewModel | AndroidViewModel + StateFlow |
| Build | Gradle 8.2 / AGP 8.2.2 / Kotlin 1.9.22 |

- **Min SDK:** 26 (Android 8.0)
- **Target SDK:** 34 (Android 14)

## Architecture

```
app/src/main/java/com/faith/medicamentos/
├── data/
│   ├── Medication.kt              # Room entity
│   ├── MedicationTime.kt          # Room entity (FK → Medication, cascade delete)
│   ├── MedicationWithTimes.kt     # @Embedded + @Relation join
│   ├── MedicationDao.kt           # CRUD + Flow queries
│   └── MedicationDatabase.kt      # Singleton Room DB + pre-population callback
├── alarm/
│   ├── AlarmScheduler.kt          # setAlarmClock() per MedicationTime.id
│   ├── AlarmReceiver.kt           # Shows notification, reschedules for next day
│   └── BootReceiver.kt            # BOOT_COMPLETED: reschedules all alarms
└── ui/
    ├── MainActivity.kt            # Compose scaffold + permission requests
    ├── AddMedicationDialog.kt     # AlertDialog with TimePickerDialog
    └── MedicationViewModel.kt     # AndroidViewModel — reschedules alarms on init
```

## Alarm Reliability

- `setAlarmClock()` is the highest-priority Android alarm — bypasses Doze mode
- Each `MedicationTime` has its own `PendingIntent` (requestCode = `time.id`)
- After each alarm fires, `AlarmReceiver` reschedules for the next day (one-shot behavior)
- On device reboot, `BootReceiver` re-reads the database and reschedules all active alarms
- On every app open, `MedicationViewModel.init` calls `rescheduleAll()` — guarantees alarms are set after fresh install without reboot
- `FLAG_IMMUTABLE` on all `PendingIntent`s (required Android 12+)
- `canScheduleExactAlarms()` checked before scheduling (Android 12+)

## Building

**Requirements (no Android Studio needed):**
- JDK 17 (Eclipse Temurin recommended)
- Android SDK with `platforms;android-34` and `build-tools;34.0.0`
- Gradle 8.2 standalone

```bash
# Set environment variables
export JAVA_HOME="C:/Program Files/Eclipse Adoptium/jdk-17.0.18.8-hotspot"
export ANDROID_HOME="C:/android-sdk"

# Build debug APK
gradle assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Install on connected device
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Testing

**109 tests total — 63 unit + 46 instrumented**

```bash
# Unit tests (JVM + Robolectric, no device needed)
gradle test

# Instrumented tests (requires connected device/emulator)
gradle connectedAndroidTest
```

| Test suite | Tests | Notes |
|---|---|---|
| `MedicationDaoTest` | 20 | CRUD, cascade delete, Flow, queries |
| `MedicationDatabaseTest` | 13 | Pre-population of 6 medications |
| `AlarmSchedulerTest` | 10 | SDK 30, ShadowAlarmManager, reschedule |
| `AlarmReceiverTest` | 9 | Notification, WakeLock, dismiss, channel |
| `MedicationViewModelTest` | 9 | DAO-level insert, delete, toggle, Flow |
| `MedicationDaoInstrumentedTest` | 15 | Real Room + Turbine Flow |
| `MainActivityTest` | 14 | Compose UI, isolated components |
| `AlarmSchedulerInstrumentedTest` | 11 | Real AlarmManager, PendingIntent verification |
| `AlarmReceiverInstrumentedTest` | 6 | Real NotificationManager, channel config |

Tested on: Motorola Edge 30 Fusion — Android 14

## Permissions

| Permission | Purpose |
|---|---|
| `POST_NOTIFICATIONS` | Show medication reminders |
| `USE_EXACT_ALARM` | Schedule exact alarms (auto-granted) |
| `SCHEDULE_EXACT_ALARM` | Fallback for older Android versions |
| `RECEIVE_BOOT_COMPLETED` | Reschedule alarms after reboot |
| `WAKE_LOCK` | Keep CPU awake while processing alarm |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Prevent OS from killing the app |
| `VIBRATE` | Vibrate on alarm |
