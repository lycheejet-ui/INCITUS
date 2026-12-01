package com.incitus.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.incitus.IncitusApp
import com.incitus.MainActivity
import com.incitus.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 训练期间的前台服务(§3.2)。常驻通知展示动作名 + 倒计时 + 暂停入口,
 * 在独立协程内订阅 [WorkoutSessionBridge],保证后台/锁屏期间通知持续更新且不拉起前台 Activity。
 */
class WorkoutService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val bridge: WorkoutSessionBridge
        get() = (application as IncitusApp).container.workoutSessionBridge

    private var lastTitle: String? = null
    private var lastText: String? = null
    private var lastPaused: Boolean? = null
    private var foregroundStarted = false
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        serviceScope.launch {
            bridge.notification.collect { snapshot ->
                if (snapshot.active) {
                    if (started) {
                        updateNotification(snapshot.title, snapshot.text, snapshot.isPaused)
                    }
                } else if (started || foregroundStarted) {
                    finish()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (intent.action == ACTION_TOGGLE_PAUSE) {
            bridge.requestTogglePause()
            if (!foregroundStarted) {
                val snap = bridge.notification.value
                if (snap.active) {
                    started = true
                    val title = snap.title.ifEmpty { getString(R.string.app_name) }
                    val text = snap.text.ifEmpty { "准备开始训练" }
                    startForegroundCompat(title, text, snap.isPaused)
                    lastTitle = title
                    lastText = text
                    lastPaused = snap.isPaused
                } else {
                    stopSelf()
                }
            }
            return START_NOT_STICKY
        }

        started = true
        val snap = bridge.notification.value
        val title = snap.title.ifEmpty { getString(R.string.app_name) }
        val text = snap.text.ifEmpty { "准备开始训练" }
        startForegroundCompat(title, text, snap.isPaused)
        lastTitle = title
        lastText = text
        lastPaused = snap.isPaused

        if (!snap.active) {
            finish()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    private fun updateNotification(title: String, text: String, paused: Boolean) {
        if (title == lastTitle && text == lastText && paused == lastPaused) return
        lastTitle = title
        lastText = text
        lastPaused = paused
        val notification = buildNotification(title, text, paused)
        if (!foregroundStarted) {
            startForegroundCompat(title, text, paused)
        } else {
            val canPost = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            if (canPost) {
                runCatching {
                    NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
                }
            }
        }
    }

    /** 训练结束或被放弃时调用:撤下常驻通知并停止服务。 */
    fun finish() {
        started = false
        foregroundStarted = false
        lastTitle = null
        lastText = null
        lastPaused = null
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching {
            NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
        }
        stopSelf()
    }

    private fun startForegroundCompat(title: String, text: String, paused: Boolean) {
        val notification = buildNotification(title, text, paused)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            foregroundStarted = true
        }
    }

    private fun buildNotification(title: String, text: String, paused: Boolean): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, WorkoutService::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .addAction(
                0,
                if (paused) "继续" else "暂停",
                toggleIntent
            )
            .build()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_workout_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_workout_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        started = false
        foregroundStarted = false
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "incitus_workout"
        const val NOTIFICATION_ID = 1001
        const val ACTION_TOGGLE_PAUSE = "com.incitus.action.TOGGLE_PAUSE"
    }
}
