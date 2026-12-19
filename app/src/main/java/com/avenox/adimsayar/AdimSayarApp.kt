package com.avenox.adimsayar

import android.app.Application
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.avenox.adimsayar.data.StepRepository
import com.avenox.adimsayar.data.db.AdimSayarDatabase
import com.avenox.adimsayar.data.prefs.PreferencesRepository
import com.avenox.adimsayar.sensor.StepSensorManager
import com.avenox.adimsayar.widget.BroadcastStepWidgetUpdater

class AdimSayarApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AdimSayarDatabase.getInstance(appContext)
    }
    val preferencesRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        PreferencesRepository(appContext)
    }
    val widgetUpdater by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        BroadcastStepWidgetUpdater(appContext)
    }
    val stepRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StepRepository(
            database,
            preferencesRepository,
            widgetUpdater,
            bootCountProvider = {
                Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
            },
            elapsedRealtimeProvider = { SystemClock.elapsedRealtime() }
        )
    }
    val stepSensorManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StepSensorManager(appContext)
    }
}
