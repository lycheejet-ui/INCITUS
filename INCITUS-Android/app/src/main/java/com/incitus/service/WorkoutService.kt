package com.incitus.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.incitus.MainActivity
import com.incitus.R

/**
 * 训练期间的前台服务(§3.2)。常驻通知展示动作名 + 倒计时 + 暂停入口,
 * 防止系统在长时间训练中回收进程。
 *
 * 同时支持绑定模式:Activity 通过 [LocalBinder] 拿到实例后推送通知内容。
 */
class WorkoutService : Service() {

    inner class LocalBinder : Binder() {
        val service: WorkoutService get() = this@WorkoutService
    }

    private val binder = LocalBinder()

    private var lastTitle: String? = null
    private var lastText: String? = null
    private var lastPaused: Boolean? = null
    private var foregroundStarted = false

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!foregroundStarted) {
            startForegroundCompat(
                getString(R.string.app_name),
                "准备开始训练",
                false
            )
        }
        return START_STICKY
    }

    /** 每秒由 UI 层推入当前状态。内容不变则不重复刷新,降低开销。 */
    fun update(title: String, text: String, paused: Boolean) {
        if (title == lastTitle && text == lastText && paused == lastPaused) return
        lastTitle = title
        lastText = text
        lastPaused = paused
        val notification = buildNotification(title, text, paused)
        if (!foregroundStarted) {
            startForegroundCompat(title, text, paused)
        } else {
            runCatching {
                NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
            }
        }
    }

    /** 训练结束或被放弃时调用:撤下常驻通知。 */
    fun finish() {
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
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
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

        val toggleIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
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
    }

    override fun onDestroy() {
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
