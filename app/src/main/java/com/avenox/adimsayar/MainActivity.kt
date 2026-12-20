package com.avenox.adimsayar

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.avenox.adimsayar.sensor.StepTrackingService
import com.avenox.adimsayar.ui.MainViewModel
import com.avenox.adimsayar.ui.screens.AdimSayarRoot
import com.avenox.adimsayar.ui.theme.AdimSayarTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.factory(application as AdimSayarApp)
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { syncPermissionState() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.refreshToday()
                    syncPermissionState()
                }
            }
        )

        if (savedInstanceState == null) requestMissingPermissions()

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            AdimSayarTheme(themeMode = uiState.themeMode) {
                AdimSayarRoot(
                    uiState = uiState,
                    onSelectRange = viewModel::selectHistoryRange,
                    onShiftDay = viewModel::shiftDay,
                    onShiftWeek = viewModel::shiftWeek,
                    onUpdateGoal = viewModel::updateDailyGoal,
                    onUpdateTheme = viewModel::updateThemeMode,
                    onUpdatePersonalInfo = viewModel::updatePersonalInfo,
                    onAdjustManualSteps = { delta ->
                        viewModel.adjustManualSteps(delta, this@MainActivity)
                    },
                    onCelebrationConsumed = viewModel::onCelebrationConsumed,
                    onToggleTracking = { enabled ->
                        viewModel.setTrackingEnabled(enabled, this@MainActivity)
                    },
                    onRequestPermissions = { onRequestPermissionsClicked() },
                    onUpdateSensitivity = viewModel::updateSensitivity,
                    onUpdateStepSource = viewModel::updateStepSourceMode,
                    onToggleKeepCpuAwake = viewModel::updateKeepCpuAwakeInAccelMode
                )
            }
        }
    }

    private fun syncPermissionState() {
        viewModel.onPermissionStateChanged(
            StepTrackingService.hasActivityRecognitionPermission(this),
            this
        )
    }

    private val permPrefs by lazy { getSharedPreferences("perm_prefs", MODE_PRIVATE) }

    private fun onRequestPermissionsClicked() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val denied = ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) !=
                PackageManager.PERMISSION_GRANTED
            val asked = permPrefs.getBoolean("asked_activity", false)
            if (denied && asked &&
                !shouldShowRequestPermissionRationale(Manifest.permission.ACTIVITY_RECOGNITION)
            ) {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.fromParts("package", packageName, null))
                )
                return
            }
        }
        requestMissingPermissions()
    }

    private fun requestMissingPermissions() {
        val missing = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Manifest.permission.ACTIVITY_RECOGNITION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            if (Manifest.permission.ACTIVITY_RECOGNITION in missing) {
                permPrefs.edit().putBoolean("asked_activity", true).apply()
            }
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}
