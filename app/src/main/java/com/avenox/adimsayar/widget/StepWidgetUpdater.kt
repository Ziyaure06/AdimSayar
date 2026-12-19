package com.avenox.adimsayar.widget

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.annotation.MainThread

const val ACTION_REFRESH_WIDGET = "com.avenox.adimsayar.ACTION_REFRESH_WIDGET"

fun interface StepWidgetUpdater {
    fun updateWidgets()
}

class BroadcastStepWidgetUpdater(context: Context) : StepWidgetUpdater {
    private val context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastUpdateAt = -UPDATE_INTERVAL_MS
    private val pendingUpdate = Runnable { updateWidgetsImmediately() }

    override fun updateWidgets() {
        if (Looper.myLooper() == mainHandler.looper) scheduleUpdate()
        else mainHandler.post { scheduleUpdate() }
    }

    private fun scheduleUpdate() {
        val delay = lastUpdateAt + UPDATE_INTERVAL_MS - SystemClock.uptimeMillis()
        mainHandler.removeCallbacks(pendingUpdate)
        if (delay <= 0L) updateWidgetsImmediately()
        else mainHandler.postDelayed(pendingUpdate, delay)
    }

    @MainThread
    internal fun updateWidgetsImmediately() {
        mainHandler.removeCallbacks(pendingUpdate)
        lastUpdateAt = SystemClock.uptimeMillis()
        try {
            context.sendBroadcast(
                Intent(context, StepWidgetProvider::class.java).setAction(ACTION_REFRESH_WIDGET)
            )
        } catch (error: SecurityException) {
            Log.w("StepWidgetUpdater", "Could not send widget refresh", error)
        }
    }

    private companion object {
        const val UPDATE_INTERVAL_MS = 1_000L
    }
}
