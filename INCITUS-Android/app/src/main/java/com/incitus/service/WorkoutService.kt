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
import android.os.PowerManager
import android.util.Log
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

    /**
     * 训练期间持有的 PARTIAL_WAKE_LOCK。
     *
     * 计时协程依赖 `delay`,设备锁屏进入 Doze 后 CPU 可能挂起,导致逐秒语音与换边震动
     * 整体错过(单调时钟只保证恢复后时间正确,不补发被跳过的事件)。
     * 前台服务本身不会阻止 CPU 休眠,必须显式持锁;服务结束即释放。
     */
    private var wakeLock: PowerManager.WakeLock? = null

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
        releaseWakeLock()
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
            acquireWakeLock()
        }.onFailure { e ->
            Log.w(TAG, "startForeground failed; notification may be missing", e)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val powerManager = getSystemService(PowerManager::class.java) ?: return
        wakeLock = powerManager
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
            .apply {
                setReferenceCounted(false)
                runCatching { acquire(WAKE_LOCK_TIMEOUT_MS) }
            }
    }

    private fun releaseWakeLock() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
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
        releaseWakeLock()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "WorkoutService"
        const val CHANNEL_ID = "incitus_workout"
        const val NOTIFICATION_ID = 1001
        const val ACTION_TOGGLE_PAUSE = "com.incitus.action.TOGGLE_PAUSE"

        private const val WAKE_LOCK_TAG = "incitus:workout"

        /** 兜底超时:即便服务异常未释放,最长 60 分钟后由系统回收,避免长期耗电。 */
        private const val WAKE_LOCK_TIMEOUT_MS = 60L * 60L * 1000L
    }
}
