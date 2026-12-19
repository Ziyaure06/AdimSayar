package com.avenox.adimsayar.sensor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.avenox.adimsayar.AdimSayarApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as AdimSayarApp
                withTimeoutOrNull(8_000L) {
                    if (app.container.preferencesRepository.getSnapshotStrict().trackingEnabled &&
                        StepTrackingService.hasActivityRecognitionPermission(app)
                    ) {
                        StepTrackingService.start(app)
                    }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                Log.w("BootReceiver", "Could not restart step tracking", error)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
