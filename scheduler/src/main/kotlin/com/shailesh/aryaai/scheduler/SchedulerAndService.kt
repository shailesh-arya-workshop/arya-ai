package com.shailesh.aryaai.scheduler

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.shailesh.aryaai.memory.AryaDatabase
import com.shailesh.aryaai.security.EmergencyStopController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Android 15-compliant Foreground Assistant Service with persistent notification,
 * real running status StateFlow, mic status indicator, and Emergency Stop button.
 * Never claims to be running when stopped.
 */
class AryaForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                _isRunning.value = false
                _isMicActive.value = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_EMERGENCY_STOP -> {
                emergencyStopHook?.invoke()
                _isMicActive.value = false
                updateNotification("ARYA AI — Emergency Stopped", "All automation halted safely.")
                return START_STICKY
            }
            else -> {
                val notification = buildNotification(
                    "ARYA AI Active",
                    if (_isMicActive.value) "Microphone active • Tap Stop to halt" else "Ready in background • Tap Stop anytime"
                )
                val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    if (hasMic) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    else ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else 0
                ServiceCompat.startForeground(this, NOTIF_ID, notification, fgsType)
                _isRunning.value = true
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        _isMicActive.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateNotification(title: String, body: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(title, body))
    }

    private fun buildNotification(title: String, body: String): Notification {
        val stopIntent = Intent(this, AryaForegroundService::class.java).setAction(ACTION_STOP)
        val stopPi = PendingIntent.getService(
            this, 101, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val emergencyIntent = Intent(this, AryaForegroundService::class.java).setAction(ACTION_EMERGENCY_STOP)
        val emergencyPi = PendingIntent.getService(
            this, 102, emergencyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_SERVICE)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Emergency Stop", emergencyPi)
            .addAction(0, "Stop Service", stopPi)
            .build()
    }

    companion object {
        const val CHANNEL_SERVICE = "arya_assistant_service"
        const val CHANNEL_REMINDERS = "arya_reminders"
        const val CHANNEL_BRIEFING = "arya_morning_briefing"
        const val ACTION_START = "com.shailesh.aryaai.action.START_SERVICE"
        const val ACTION_STOP = "com.shailesh.aryaai.action.STOP_SERVICE"
        const val ACTION_EMERGENCY_STOP = "com.shailesh.aryaai.action.EMERGENCY_STOP"
        private const val NOTIF_ID = 4501

        var emergencyStopHook: (() -> Unit)? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isMicActive = MutableStateFlow(false)
        val isMicActive: StateFlow<Boolean> = _isMicActive.asStateFlow()

        fun setMicActive(active: Boolean) { _isMicActive.value = active }

        fun start(context: Context) {
            val intent = Intent(context, AryaForegroundService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, AryaForegroundService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }

        fun createChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.createNotificationChannel(NotificationChannel(CHANNEL_SERVICE, "ARYA Background Agent", NotificationManager.IMPORTANCE_LOW))
                nm.createNotificationChannel(NotificationChannel(CHANNEL_REMINDERS, "ARYA Reminders", NotificationManager.IMPORTANCE_HIGH))
                nm.createNotificationChannel(NotificationChannel(CHANNEL_BRIEFING, "ARYA Morning Briefing", NotificationManager.IMPORTANCE_DEFAULT))
            }
        }
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        AryaForegroundService.createChannels(applicationContext)
        val title = inputData.getString("title") ?: "ARYA Reminder"
        val body = inputData.getString("body") ?: "Samay ho gaya hai!"
        val id = inputData.getInt("notifId", (System.currentTimeMillis() % 100000).toInt())
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(applicationContext, AryaForegroundService.CHANNEL_REMINDERS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify(id, notif)
        return Result.success()
    }
}

class MorningBriefingWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        AryaForegroundService.createChannels(applicationContext)
        val db = AryaDatabase.getInstance(applicationContext)
        val upcoming = db.reminderTaskDao().getUpcomingReminders(System.currentTimeMillis() + 86_400_000L)
        val summary = if (upcoming.isEmpty()) {
            "Aapki Morning Briefing taiyaar hai. Mausam aur Bihar/India news dekhne ke liye open karein."
        } else {
            "Morning Briefing: Aaj ${upcoming.size} upcoming reminders hain (${upcoming.first().title})."
        }
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(applicationContext, AryaForegroundService.CHANNEL_BRIEFING)
            .setSmallIcon(android.R.drawable.ic_menu_today)
            .setContentTitle("Good Morning — ARYA AI")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setAutoCancel(true)
            .build()
        nm.notify(4502, notif)
        return Result.success()
    }
}

class AryaWorkScheduler(private val context: Context) {
    private val workManager = WorkManager.getInstance(context)

    fun scheduleMorningBriefing(hour: Int = 7, minute: Int = 0) {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val initialDelayMs = (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
        val req = PeriodicWorkRequestBuilder<MorningBriefingWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_MORNING_BRIEFING, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun cancelMorningBriefing() {
        workManager.cancelUniqueWork(WORK_MORNING_BRIEFING)
    }

    fun scheduleOneTimeReminder(title: String, body: String, delayMs: Long) {
        val req = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs.coerceAtLeast(1000L), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("title" to title, "body" to body))
            .build()
        workManager.enqueue(req)
    }

    companion object {
        const val WORK_MORNING_BRIEFING = "arya_morning_briefing_work"
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // Re-schedule morning briefing cleanly after reboot without violating Android 15 mic FGS rules
            AryaWorkScheduler(context).scheduleMorningBriefing()
        }
    }
}
