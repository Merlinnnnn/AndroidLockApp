package com.tri.applocker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat

class AppLockMonitorService : Service() {

    companion object {
        private const val CHANNEL_ID = "app_lock_silent_channel"
        private const val NOTIFICATION_ID = 101

        // Adaptive intervals: fast reaction on navigation, relaxed while staying inside an unlocked app
        private const val INTERVAL_ACTIVE_MS = 300L
        private const val INTERVAL_RELAXED_MS = 900L

        @Volatile
        private var currentUnlockedPackage: String? = null

        @Volatile
        private var isLockScreenShowingFor: String? = null

        fun markPackageUnlocked(packageName: String) {
            currentUnlockedPackage = packageName
            if (isLockScreenShowingFor == packageName) {
                isLockScreenShowingFor = null
            }
        }

        fun clearLockScreenShowing(packageName: String?) {
            if (packageName == null || isLockScreenShowingFor == packageName) {
                isLockScreenShowingFor = null
            }
        }

        fun resetSession() {
            currentUnlockedPackage = null
            isLockScreenShowingFor = null
        }

        fun syncServiceState(context: Context) {
            val appCtx = context.applicationContext
            val shouldRun = AppPreferences.isLockEnabled(appCtx) &&
                AppPreferences.hasPin(appCtx) &&
                AppPreferences.getLockedPackages(appCtx).isNotEmpty() &&
                PermissionHelper.hasAllRequiredPermissions(appCtx)

            val intent = Intent(appCtx, AppLockMonitorService::class.java)
            if (shouldRun) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        appCtx.startForegroundService(intent)
                    } else {
                        appCtx.startService(intent)
                    }
                } catch (_: Exception) {
                }
            } else {
                resetSession()
                appCtx.stopService(intent)
            }
        }
    }

    private var workerThread: HandlerThread? = null
    private var workerHandler: Handler? = null
    private var usageStatsManager: UsageStatsManager? = null
    private var powerManager: PowerManager? = null

    private var lastKnownForegroundPkg: String? = null
    private var lastQueryEndTimeMs: Long = 0L
    private var isMonitoring = false
    private var screenReceiverRegistered = false

    // Reusable single Event object to avoid garbage collection allocations on every tick
    private val reusableEvent = UsageEvents.Event()

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    // Zero CPU while screen is off: completely remove callbacks and re-lock apps
                    stopMonitoringLoop()
                    resetSession()
                    lastKnownForegroundPkg = null
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    startMonitoringLoop()
                }
            }
        }
    }

    private val checkRunnable = object : Runnable {
        override fun run() {
            if (!isMonitoring) return

            // Double check interactive state: if screen turned off, go completely idle (0% CPU)
            if (powerManager?.isInteractive == false) {
                stopMonitoringLoop()
                resetSession()
                return
            }

            // Auto-stop service if user removed all locked apps or turned off master switch
            if (!AppPreferences.isLockEnabled(this@AppLockMonitorService) ||
                !AppPreferences.hasPin(this@AppLockMonitorService) ||
                AppPreferences.getLockedPackages(this@AppLockMonitorService).isEmpty() ||
                !PermissionHelper.hasAllRequiredPermissions(this@AppLockMonitorService)
            ) {
                stopSelf()
                return
            }

            val nextDelay = inspectForegroundAndLockIfNeeded()
            if (isMonitoring) {
                workerHandler?.postDelayed(this, nextDelay)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager

        val thread = HandlerThread("AppLockMonitor", android.os.Process.THREAD_PRIORITY_BACKGROUND)
        thread.start()
        workerThread = thread
        workerHandler = Handler(thread.looper)

        createSilentNotificationChannel()
        startForegroundCompat()
        registerScreenStateReceiver()

        if (powerManager?.isInteractive != false) {
            startMonitoringLoop()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        if (powerManager?.isInteractive != false) {
            startMonitoringLoop()
        }
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val notification = buildSilentNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startMonitoringLoop() {
        if (isMonitoring) return
        isMonitoring = true
        lastQueryEndTimeMs = System.currentTimeMillis() - 2500L
        workerHandler?.removeCallbacks(checkRunnable)
        workerHandler?.post(checkRunnable)
    }

    private fun stopMonitoringLoop() {
        isMonitoring = false
        workerHandler?.removeCallbacks(checkRunnable)
    }

    private fun inspectForegroundAndLockIfNeeded(): Long {
        val usm = usageStatsManager ?: return INTERVAL_RELAXED_MS
        val now = System.currentTimeMillis()
        // Only query the tiny delta since last check (with small 400ms overlap, max 3s window)
        val beginTime = (lastQueryEndTimeMs - 400L).coerceAtLeast(now - 3000L)
        lastQueryEndTimeMs = now

        var newestPkg: String? = null
        var newestTimestamp = 0L

        try {
            val events = usm.queryEvents(beginTime, now)
            while (events != null && events.hasNextEvent()) {
                events.getNextEvent(reusableEvent)
                val type = reusableEvent.eventType
                if (type == UsageEvents.Event.ACTIVITY_RESUMED ||
                    type == UsageEvents.Event.MOVE_TO_FOREGROUND
                ) {
                    val pkg = reusableEvent.packageName
                    if (pkg != null && reusableEvent.timeStamp >= newestTimestamp && !isTransientOverlay(pkg)) {
                        newestTimestamp = reusableEvent.timeStamp
                        newestPkg = pkg
                    }
                }
            }
        } catch (_: Exception) {
            return INTERVAL_RELAXED_MS
        }

        val currentPkg = newestPkg ?: lastKnownForegroundPkg ?: return INTERVAL_ACTIVE_MS
        lastKnownForegroundPkg = currentPkg

        // Do not disturb when our own app (LockActivity or MainActivity) is in foreground
        if (currentPkg == packageName) {
            return INTERVAL_ACTIVE_MS
        }

        // If user switched away from an unlocked app to Home or another app, re-arm the lock!
        val unlocked = currentUnlockedPackage
        if (unlocked != null && unlocked != currentPkg) {
            currentUnlockedPackage = null
        }

        // Check if current foreground app is locked
        if (AppPreferences.isPackageLocked(this, currentPkg)) {
            if (currentUnlockedPackage == currentPkg) {
                // User already entered PIN for this session -> relax polling to save even more CPU
                return INTERVAL_RELAXED_MS
            }
            if (isLockScreenShowingFor != currentPkg) {
                isLockScreenShowingFor = currentPkg
                val lockIntent = Intent(this, LockActivity::class.java).apply {
                    putExtra(LockActivity.EXTRA_TARGET_PACKAGE, currentPkg)
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION
                    )
                }
                startActivity(lockIntent)
            }
            return INTERVAL_ACTIVE_MS
        }

        return INTERVAL_ACTIVE_MS
    }

    private fun isTransientOverlay(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg == "android" ||
            pkg.contains("inputmethod") ||
            pkg.contains("honeyboard") ||
            pkg.contains("keyboard") ||
            pkg.contains("permissioncontroller")
    }

    private fun registerScreenStateReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
        screenReceiverRegistered = true
    }

    private fun createSilentNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Bảo vệ Khóa Ứng Dụng (Tiết kiệm pin)",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Giữ chế độ khóa ứng dụng hoạt động ổn định, tự ngắt khi tắt màn hình"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildSilentNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle("Khóa Ứng Dụng đang bật")
            .setContentText("Tương thích 100% App Ngân Hàng • Ngủ tự động khi tắt màn")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopMonitoringLoop()
        if (screenReceiverRegistered) {
            try {
                unregisterReceiver(screenReceiver)
            } catch (_: Exception) {
            }
            screenReceiverRegistered = false
        }
        workerThread?.quitSafely()
        workerThread = null
        workerHandler = null
        super.onDestroy()
    }
}
