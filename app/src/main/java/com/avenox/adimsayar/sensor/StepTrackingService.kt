package com.avenox.adimsayar.sensor

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.avenox.adimsayar.AdimSayarApp
import com.avenox.adimsayar.MainActivity
import com.avenox.adimsayar.R
import com.avenox.adimsayar.data.prefs.StepSourceMode
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class StepTrackingService : LifecycleService() {
    private val container get() = (application as AdimSayarApp).container
    private val repository get() = container.stepRepository
    private val notificationManager get() = requireNotNull(getSystemService(NotificationManager::class.java))
    private val powerManager by lazy { requireNotNull(getSystemService(PowerManager::class.java)) }
    private val openApp by lazy {
        PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
    private val todayDate = MutableStateFlow(LocalDate.now().toString())
    private val sensorReadings = Channel<SensorReading>(Channel.UNLIMITED)
    private var sensorSession: SensorSession? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var trackingJob: Job? = null
    private var receiverRegistered = false
    private var lastNotifiedSteps = 0
    private var lastNotifiedGoal = 8000
    private var lastUpdateAt = -SCREEN_OFF_INTERVAL_MS

    private val dateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            lifecycleScope.launch {
                try {
                    if (intent.action == ACTION_SYNC_NOTIFICATION) {
                        val (steps, goal) = repository.getTodaySnapshot()
                        updateNotification(steps, goal)
                    } else {
                        todayDate.value = repository.ensureTodayRow().date
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Date/sync receiver error", e)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (!hasActivityRecognitionPermission(this)) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (trackingJob != null) return START_STICKY

        try {
            createNotificationChannel()
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            } else {
                0
            }
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification(lastNotifiedSteps, lastNotifiedGoal), type
            )
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            Log.w(TAG, "Could not start foreground step tracking", error)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        trackingJob = lifecycleScope.launch {
            val preferences = container.preferencesRepository.getSnapshot()
            if (!preferences.trackingEnabled) {
                stopSelf()
                return@launch
            }
            todayDate.value = repository.ensureTodayRow().date
            registerDateReceiver()
            _running.value = true
            launch { observeNotification() }
            launch { observeSensors() }
            for (reading in sensorReadings) {
                if (reading.session !== sensorSession) continue
                try {
                    when (reading) {
                        is SensorReading.Total -> repository.recordSensorTotal(reading.value, reading.session.mode)
                        is SensorReading.Detected -> repository.recordDetectedSteps(reading.count, reading.session.mode)
                    }
                    todayDate.value = LocalDate.now().toString()
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Could not persist step reading", error)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        _running.value = false
        trackingJob?.cancel()
        updateWakeLock(false)
        container.stepSensorManager.stop()
        sensorReadings.cancel()
        if (receiverRegistered) unregisterReceiver(dateReceiver)
        super.onDestroy()
    }

    private suspend fun observeSensors() {
        val manager = container.stepSensorManager
        repository.preferencesFlow.combine(manager.activeSensorType) { prefs, _ -> prefs }
            .collect { prefs ->
                if (!prefs.trackingEnabled) {
                    updateWakeLock(false)
                    stopSelf()
                    return@collect
                }
                manager.updateSensitivity(prefs.sensitivity)
                if (sensorSession?.mode != prefs.stepSourceMode) {
                    updateWakeLock(false)
                    val session = SensorSession(prefs.stepSourceMode)
                    sensorSession = session
                    manager.start(
                        session.mode,
                        onStepCounterTotal = { sensorReadings.trySend(SensorReading.Total(session, it)) },
                        onStepsDetected = { sensorReadings.trySend(SensorReading.Detected(session, it)) }
                    )
                }
                updateWakeLock(
                    prefs.keepCpuAwakeInAccelMode &&
                        manager.activeSensorType.value == ActiveSensorType.ACCELEROMETER_FALLBACK
                )
            }
    }

    @SuppressLint("WakelockTimeout")
    private fun updateWakeLock(keepAwake: Boolean) {
        if (keepAwake) {
            val lock = wakeLock ?: powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK, "AdimSayar:AccelStepLock"
            ).also { wakeLock = it }
            if (!lock.isHeld) lock.acquire()
        } else {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
    }

    private fun registerDateReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(this, dateReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(
            this,
            dateReceiver,
            IntentFilter(ACTION_SYNC_NOTIFICATION),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    private suspend fun observeNotification() {
        todayDate.collectLatest { date ->
            repository.observeToday(date)
                .filterNotNull()
                .map { it.steps to it.goal }
                .distinctUntilChanged()
                .collectLatest { (steps, goal) ->
                    while (steps != lastNotifiedSteps || goal != lastNotifiedGoal) {
                        val interactive = powerManager.isInteractive
                        val interval = if (interactive) SCREEN_ON_INTERVAL_MS else SCREEN_OFF_INTERVAL_MS
                        val remaining = lastUpdateAt + interval - SystemClock.elapsedRealtime()
                        val largeIncrease = !interactive && steps.toLong() - lastNotifiedSteps >= SCREEN_OFF_STEP_DELTA
                        if (remaining <= 0L || largeIncrease) {
                            updateNotification(steps, goal)
                            container.widgetUpdater.updateWidgetsImmediately()
                            break
                        }
                        delay(remaining)
                    }
                }
        }
    }

    private fun updateNotification(steps: Int, goal: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationManager.notify(NOTIFICATION_ID, notification(steps, goal))
        }
        lastNotifiedSteps = steps
        lastNotifiedGoal = goal
        lastUpdateAt = SystemClock.elapsedRealtime()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Adım takibi", NotificationManager.IMPORTANCE_LOW)
            .apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
        notificationManager.createNotificationChannel(channel)
    }

    private fun notification(steps: Int, goal: Int): Notification {
        val percent = if (goal > 0) (steps.toLong() * 100 / goal) else 0L
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_steps)
            .setContentTitle("$steps adım")
            .setContentText("Hedef: $goal adım (%$percent)")
            .setContentIntent(openApp)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setOngoing(true)
            .build()
    }

    private class SensorSession(val mode: StepSourceMode)

    private sealed interface SensorReading {
        val session: SensorSession

        data class Total(override val session: SensorSession, val value: Long) : SensorReading
        data class Detected(override val session: SensorSession, val count: Int) : SensorReading
    }

    companion object {
        private const val TAG = "StepTrackingService"
        private const val CHANNEL_ID = "adim_sayar_tracking"
        private const val NOTIFICATION_ID = 1
        private const val SCREEN_ON_INTERVAL_MS = 1_500L
        private const val SCREEN_OFF_INTERVAL_MS = 15_000L
        private const val SCREEN_OFF_STEP_DELTA = 25L
        const val ACTION_SYNC_NOTIFICATION = "com.avenox.adimsayar.ACTION_SYNC_NOTIFICATION"

        private val _running = MutableStateFlow(false)
        internal val running = _running.asStateFlow()
        val isRunning: Boolean get() = running.value

        fun syncNotification(context: Context) {
            if (isRunning) {
                context.sendBroadcast(Intent(ACTION_SYNC_NOTIFICATION).setPackage(context.packageName))
            }
        }

        fun start(context: Context) {
            if (!hasActivityRecognitionPermission(context)) return
            try {
                ContextCompat.startForegroundService(context, Intent(context, StepTrackingService::class.java))
            } catch (error: IllegalStateException) {
                Log.w(TAG, "Foreground step tracking could not start", error)
            } catch (error: SecurityException) {
                Log.w(TAG, "Foreground step tracking permission is unavailable", error)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, StepTrackingService::class.java))
        }

        fun hasActivityRecognitionPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED
    }
}
