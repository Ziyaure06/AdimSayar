package com.avenox.adimsayar.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.avenox.adimsayar.data.prefs.Gender
import com.avenox.adimsayar.data.prefs.StepSensitivity
import com.avenox.adimsayar.data.prefs.StepSourceMode
import com.avenox.adimsayar.data.prefs.ThemeMode
import com.avenox.adimsayar.domain.HistoryRange
import com.avenox.adimsayar.ui.MainUiState
import com.avenox.adimsayar.ui.components.AppIcons
import com.avenox.adimsayar.ui.components.FireworksOverlay
import com.avenox.adimsayar.ui.components.GoalSettingsSheet
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun AdimSayarRoot(
    uiState: MainUiState,
    onSelectRange: (HistoryRange) -> Unit,
    onShiftDay: (Int) -> Unit,
    onShiftWeek: (Int) -> Unit,
    onUpdateGoal: (Int) -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdatePersonalInfo: (weightKg: Int, heightCm: Int, age: Int, gender: Gender) -> Unit,
    onAdjustManualSteps: (Int) -> Unit,
    onCelebrationConsumed: () -> Unit,
    onToggleTracking: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit,
    onUpdateSensitivity: (StepSensitivity) -> Unit,
    onUpdateStepSource: (StepSourceMode) -> Unit,
    onToggleKeepCpuAwake: (Boolean) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Header(
                    dateText = formatTurkishDate(uiState.todayDate),
                    onOpenSettings = { showSettings = true }
                )
            },
            bottomBar = {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.background,
                        tonalElevation = 0.dp
                    ) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(AppIcons.Walk, contentDescription = null) },
                            label = { Text("Bugün") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(AppIcons.BarChart, contentDescription = null) },
                            label = { Text("Geçmiş") }
                        )
                    }
                }
            }
        ) { padding ->
            Crossfade(
                targetState = selectedTab,
                modifier = Modifier.padding(padding),
                label = "tabs"
            ) { tab ->
                if (tab == 0) {
                    TodayScreen(
                        uiState = uiState,
                        onOpenSettings = { showSettings = true },
                        onRequestPermissions = onRequestPermissions,
                        onEnableTracking = { onToggleTracking(true) }
                    )
                } else {
                    HistoryScreen(
                        uiState = uiState,
                        onSelectRange = onSelectRange,
                        onShiftDay = onShiftDay,
                        onShiftWeek = onShiftWeek
                    )
                }
            }
        }

        FireworksOverlay(
            trigger = uiState.shouldCelebrateGoal,
            onFinished = onCelebrationConsumed
        )
    }

    if (showSettings) {
        GoalSettingsSheet(
            currentGoal = uiState.dailyGoal,
            weightKg = uiState.weightKg,
            heightCm = uiState.heightCm,
            age = uiState.age,
            gender = uiState.gender,
            themeMode = uiState.themeMode,
            trackingEnabled = uiState.trackingEnabled,
            activeSensorType = uiState.activeSensorType,
            sensitivity = uiState.sensitivity,
            onSelectSensitivity = onUpdateSensitivity,
            stepSourceMode = uiState.stepSourceMode,
            keepCpuAwakeInAccelMode = uiState.keepCpuAwakeInAccelMode,
            sensorCapabilities = uiState.sensorCapabilities,
            onSelectStepSource = onUpdateStepSource,
            onToggleKeepCpuAwake = onToggleKeepCpuAwake,
            onDismiss = { showSettings = false },
            onSaveGoal = onUpdateGoal,
            onSavePersonalInfo = onUpdatePersonalInfo,
            onAdjustManualSteps = onAdjustManualSteps,
            onSelectTheme = onUpdateTheme,
            onToggleTracking = onToggleTracking
        )
    }
}

@Composable
private fun Header(dateText: String, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "AdımSayar",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = AppIcons.Tune,
                contentDescription = "Ayarlar",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatTurkishDate(iso: String): String {
    val tr = Locale("tr", "TR")
    val date = runCatching { LocalDate.parse(iso) }.getOrElse { LocalDate.now() }
    val month = date.month.getDisplayName(TextStyle.FULL, tr)
    val day = date.dayOfWeek.getDisplayName(TextStyle.FULL, tr)
    return "${date.dayOfMonth} $month, $day"
}
