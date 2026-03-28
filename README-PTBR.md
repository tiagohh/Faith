# MedicamentosApp

App Android pessoal de lembretes de remédios criado durante uma emergência médica real. Dispara alarmes confiáveis mesmo em modo soneca (Doze), funciona completamente offline e não requer conta nem conexão com a internet.

## Funcionalidades

- 6 medicamentos pré-carregados a partir de uma receita médica real
- Alarmes confiáveis usando `AlarmManager.setAlarmClock()` — bypassa o modo Doze do Android
- Alarmes sobrevivem a reinicializações do dispositivo (`BootReceiver`)
- Alarmes agendados automaticamente a cada abertura do app (sem necessidade de reboot após install fresco)
- Adicionar, remover e ativar/desativar medicamentos e horários
- Ação "Tomei" dispensa a notificação diretamente da tela de bloqueio
- Totalmente offline — sem telemetria, sem rede, sem contas

## Stack Tecnológico

| Camada | Tecnologia |
|---|---|
| Linguagem | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Banco de dados | Room 2.6.1 (SQLite) |
| Alarmes | AlarmManager.setAlarmClock() |
| Assíncrono | Coroutines + Flow |
| ViewModel | AndroidViewModel + StateFlow |
| Build | Gradle 8.2 / AGP 8.2.2 / Kotlin 1.9.22 |

- **Min SDK:** 26 (Android 8.0)
- **Target SDK:** 34 (Android 14)

## Arquitetura

```
app/src/main/java/com/faith/medicamentos/
├── data/
│   ├── Medication.kt              # Entidade Room
│   ├── MedicationTime.kt          # Entidade Room (FK → Medication, cascade delete)
│   ├── MedicationWithTimes.kt     # Join @Embedded + @Relation
│   ├── MedicationDao.kt           # CRUD + queries com Flow
│   └── MedicationDatabase.kt      # Singleton Room DB + callback de pré-carga
├── alarm/
│   ├── AlarmScheduler.kt          # setAlarmClock() por MedicationTime.id
│   ├── AlarmReceiver.kt           # Exibe notificação, reagenda para o dia seguinte
│   └── BootReceiver.kt            # BOOT_COMPLETED: reagenda todos os alarmes
└── ui/
    ├── MainActivity.kt            # Scaffold Compose + solicitação de permissões
    ├── AddMedicationDialog.kt     # AlertDialog com TimePickerDialog nativo
    └── MedicationViewModel.kt     # AndroidViewModel — reagenda alarmes no init
```

## Confiabilidade dos Alarmes

- `setAlarmClock()` é o alarme de maior prioridade no Android — bypassa o modo Doze
- Cada `MedicationTime` tem seu próprio `PendingIntent` (requestCode = `time.id`)
- Após cada disparo, `AlarmReceiver` reagenda para o dia seguinte (comportamento one-shot)
- No reboot do dispositivo, `BootReceiver` relê o banco e reagenda todos os alarmes ativos
- A cada abertura do app, `MedicationViewModel.init` chama `rescheduleAll()` — garante alarmes após install fresco sem reboot
- `FLAG_IMMUTABLE` em todos os `PendingIntent`s (obrigatório Android 12+)
- `canScheduleExactAlarms()` verificado antes de agendar (Android 12+)

## Como Compilar

**Requisitos (sem Android Studio):**
- JDK 17 (Eclipse Temurin recomendado)
- Android SDK com `platforms;android-34` e `build-tools;34.0.0`
- Gradle 8.2 standalone

```bash
# Configurar variáveis de ambiente
export JAVA_HOME="C:/Program Files/Eclipse Adoptium/jdk-17.0.18.8-hotspot"
export ANDROID_HOME="C:/android-sdk"

# Compilar APK de debug
gradle assembleDebug
# Saída: app/build/outputs/apk/debug/app-debug.apk

# Instalar no dispositivo conectado
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Testes

**109 testes no total — 63 unitários + 46 instrumentados**

```bash
# Testes unitários (JVM + Robolectric, sem dispositivo)
gradle test

# Testes instrumentados (requer dispositivo ou emulador conectado)
gradle connectedAndroidTest
```

| Suite de testes | Testes | Observações |
|---|---|---|
| `MedicationDaoTest` | 20 | CRUD, cascade delete, Flow, queries |
| `MedicationDatabaseTest` | 13 | Pré-carga dos 6 medicamentos |
| `AlarmSchedulerTest` | 10 | SDK 30, ShadowAlarmManager, reagendamento |
| `AlarmReceiverTest` | 9 | Notificação, WakeLock, dismiss, canal |
| `MedicationViewModelTest` | 9 | Insert, delete, toggle, Flow no DAO |
| `MedicationDaoInstrumentedTest` | 15 | Room real + Turbine Flow |
| `MainActivityTest` | 14 | UI Compose, componentes isolados |
| `AlarmSchedulerInstrumentedTest` | 11 | AlarmManager real, verificação de PendingIntent |
| `AlarmReceiverInstrumentedTest` | 6 | NotificationManager real, configuração do canal |

Testado em: Motorola Edge 30 Fusion — Android 14

## Permissões

| Permissão | Finalidade |
|---|---|
| `POST_NOTIFICATIONS` | Exibir lembretes de medicamentos |
| `USE_EXACT_ALARM` | Agendar alarmes exatos (concedida automaticamente) |
| `SCHEDULE_EXACT_ALARM` | Fallback para versões antigas do Android |
| `RECEIVE_BOOT_COMPLETED` | Reagendar alarmes após reboot |
| `WAKE_LOCK` | Manter CPU ativa durante processamento do alarme |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Evitar que o OS mate o app |
| `VIBRATE` | Vibrar no alarme |
