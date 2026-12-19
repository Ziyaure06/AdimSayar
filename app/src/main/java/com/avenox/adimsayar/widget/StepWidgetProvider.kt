package com.avenox.adimsayar.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import com.avenox.adimsayar.AdimSayarApp
import com.avenox.adimsayar.MainActivity
import com.avenox.adimsayar.R
import com.avenox.adimsayar.domain.StepMetricsCalculator
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StepWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        refresh(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        refresh(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, StepWidgetProvider::class.java))
            if (ids.isNotEmpty()) refresh(context, manager, ids)
        }
    }

    private fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        scope.launch {
            try {
                val container = (appContext as AdimSayarApp).container
                val (steps, goal) = container.stepRepository.getTodaySnapshot()
                val prefs = container.preferencesRepository.getSnapshot()
                val km = StepMetricsCalculator.distanceKm(steps, prefs.heightCm, prefs.gender)
                val views = buildViews(appContext, steps, goal, km)
                manager.updateAppWidget(ids, views)
            } catch (error: Exception) {
                Log.w(TAG, "Could not update step widget", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun buildViews(context: Context, steps: Int, goal: Int, km: Double): RemoteViews {
        val locale = Locale("tr", "TR")
        val percent = if (goal > 0) {
            (steps.toLong() * 100 / goal).coerceIn(0L, 100L).toInt()
        } else 0

        val views = RemoteViews(context.packageName, R.layout.widget_step_counter)
        views.setTextViewText(R.id.widget_steps_count, NumberFormat.getIntegerInstance(locale).format(steps))
        views.setTextViewText(R.id.widget_percent, "%$percent")
        views.setProgressBar(R.id.widget_progress, 100, percent, false)
        views.setTextViewText(
            R.id.widget_goal,
            "Hedef " + NumberFormat.getIntegerInstance(locale).format(goal)
        )
        views.setTextViewText(R.id.widget_distance, String.format(locale, "%.1f km", km))

        val launch = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pending)
        return views
    }

    private companion object {
        const val TAG = "StepWidgetProvider"
        const val REQUEST_CODE_OPEN_APP = 1001
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
