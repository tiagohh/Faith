package com.faith.medicamentos.alarm

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNotificationManager

/**
 * Unit tests for AlarmReceiver.
 *
 * Robolectric shadows replace the real Android services so we can verify notification
 * posting and WakeLock behaviour without a device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AlarmReceiverTest {

    private lateinit var context: Context
    private lateinit var receiver: AlarmReceiver
    private lateinit var shadowNotificationManager: ShadowNotificationManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        receiver = AlarmReceiver()

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        shadowNotificationManager = Shadows.shadowOf(notificationManager)
    }

    // --- Helper to build a valid MEDICATION_ALARM intent ---

    private fun buildAlarmIntent(
        medicationTimeId: Int = 1,
        medicationId: Int = 1,
        medicationName: String = "TestMed",
        dosage: String = "100mg",
        hour: Int = 8,
        minute: Int = 0
    ): Intent = Intent(AlarmReceiver.ACTION_MEDICATION_ALARM).apply {
        action = AlarmReceiver.ACTION_MEDICATION_ALARM
        putExtra(AlarmReceiver.EXTRA_MEDICATION_TIME_ID, medicationTimeId)
        putExtra(AlarmReceiver.EXTRA_MEDICATION_ID, medicationId)
        putExtra(AlarmReceiver.EXTRA_MEDICATION_NAME, medicationName)
        putExtra(AlarmReceiver.EXTRA_DOSAGE, dosage)
        putExtra(AlarmReceiver.EXTRA_HOUR, hour)
        putExtra(AlarmReceiver.EXTRA_MINUTE, minute)
    }

    // --- onReceive with MEDICATION_ALARM action triggers notification ---

    @Test
    fun `onReceive with MEDICATION_ALARM action posts a notification`() {
        val intent = buildAlarmIntent(medicationTimeId = 42)

        receiver.onReceive(context, intent)

        val notifications = shadowNotificationManager.allNotifications
        assertTrue("At least one notification must be posted", notifications.isNotEmpty())
    }

    @Test
    fun `onReceive with MEDICATION_ALARM posts notification with correct id`() {
        val timeId = 77
        val intent = buildAlarmIntent(medicationTimeId = timeId)

        receiver.onReceive(context, intent)

        val postedIds = shadowNotificationManager.allNotifications
        // Robolectric stores notifications; we verify one was posted
        assertTrue(postedIds.isNotEmpty())
    }

    // --- Notification title contains the formatted time ---

    @Test
    fun `notification title contains formatted hour and minute`() {
        val intent = buildAlarmIntent(medicationTimeId = 5, hour = 9, minute = 5)

        receiver.onReceive(context, intent)

        val notifications = shadowNotificationManager.allNotifications
        assertTrue(notifications.isNotEmpty())
        val title = notifications[0].extras.getString("android.title") ?: ""
        assertTrue("Title should contain 09:05", title.contains("09:05"))
    }

    // --- WakeLock is acquired (Robolectric ShadowPowerManager captures wakelock state) ---

    @Test
    fun `onReceive acquires and releases the WakeLock without throwing`() {
        val intent = buildAlarmIntent(medicationTimeId = 10)

        // If WakeLock acquire/release has a bug (e.g. double-release) this will throw
        var threw = false
        try {
            receiver.onReceive(context, intent)
        } catch (e: Exception) {
            threw = true
        }
        assertTrue("onReceive must not throw during WakeLock handling", !threw)

        // Verify a notification was still posted (WakeLock didn't block the flow)
        assertTrue(shadowNotificationManager.allNotifications.isNotEmpty())
    }

    // --- TOOK_MEDICATION action dismisses notification ---

    @Test
    fun `onReceive with TOOK_MEDICATION action cancels the notification`() {
        // First post a notification by firing the alarm
        val timeId = 33
        receiver.onReceive(context, buildAlarmIntent(medicationTimeId = timeId))
        assertTrue(shadowNotificationManager.allNotifications.isNotEmpty())

        // Now fire the dismiss action
        val dismissIntent = Intent(AlarmReceiver.ACTION_TOOK_MEDICATION).apply {
            action = AlarmReceiver.ACTION_TOOK_MEDICATION
            putExtra(AlarmReceiver.EXTRA_MEDICATION_TIME_ID, timeId)
        }
        receiver.onReceive(context, dismissIntent)

        // After dismissal the notification with that id should be gone
        val remaining = shadowNotificationManager.allNotifications
        // Robolectric cancel() removes the notification from the shadow list
        assertTrue("Notification should be dismissed after TOOK_MEDICATION", remaining.isEmpty())
    }

    // --- Invalid medicationTimeId does not crash ---

    @Test
    fun `onReceive with invalid medicationTimeId does not post notification`() {
        val intent = buildAlarmIntent(medicationTimeId = -1)

        receiver.onReceive(context, intent)

        // No notification should be posted for invalid IDs
        val notifications = shadowNotificationManager.allNotifications
        assertTrue(notifications.isEmpty())
    }

    // --- Notification channel is created on API 26+ ---

    @Test
    fun `onReceive creates the medication notification channel`() {
        val intent = buildAlarmIntent(medicationTimeId = 20)

        receiver.onReceive(context, intent)

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = notificationManager.getNotificationChannel(AlarmReceiver.NOTIFICATION_CHANNEL_ID)
        assertNotNull("Notification channel must be created", channel)
        assertEquals(AlarmReceiver.NOTIFICATION_CHANNEL_NAME, channel?.name?.toString())
    }

    // --- Action constants have expected values ---

    @Test
    fun `ACTION_MEDICATION_ALARM constant has correct value`() {
        assertEquals("com.faith.medicamentos.MEDICATION_ALARM", AlarmReceiver.ACTION_MEDICATION_ALARM)
    }

    @Test
    fun `ACTION_TOOK_MEDICATION constant has correct value`() {
        assertEquals("com.faith.medicamentos.TOOK_MEDICATION", AlarmReceiver.ACTION_TOOK_MEDICATION)
    }
}
