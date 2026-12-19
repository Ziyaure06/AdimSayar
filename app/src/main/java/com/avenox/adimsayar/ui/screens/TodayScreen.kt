package com.avenox.adimsayar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.avenox.adimsayar.sensor.ActiveSensorType
import com.avenox.adimsayar.ui.MainUiState
import com.avenox.adimsayar.ui.components.MetricStatRow
import com.avenox.adimsayar.ui.components.PermissionBanner
import com.avenox.adimsayar.ui.components.StepProgressRing
import java.text.NumberFormat
import java.util.Locale

@Composable
fun TodayScreen(
    uiState: MainUiState,
    onOpenSettings: () -> Unit,
    onRequestPermissions: () -> Unit,
    onEnableTracking: () -> Unit,
    modifier: Modifier = Modifier
) {
    val needsAttention = !uiState.hasActivityPermission || !uiState.trackingEnabled ||
        uiState.activeSensorType == ActiveSensorType.NONE
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (needsAttention) {
            PermissionBanner(
                hasActivityPermission = uiState.hasActivityPermission,
                activeSensorType = uiState.activeSensorType,
                trackingEnabled = uiState.trackingEnabled,
                onRequestPermission = onRequestPermissions,
                onEnableTracking = onEnableTracking,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.size(16.dp))
        }

        Spacer(Modifier.size(24.dp))
        StepProgressRing(
            steps = uiState.todaySteps,
            goal = uiState.dailyGoal,
            progress = uiState.progress,
            overGoalProgress = uiState.overGoalProgress,
            completedLaps = uiState.completedLaps
        )
        Spacer(Modifier.size(24.dp))

        StatusPill(uiState = uiState, onClick = onOpenSettings)

        Spacer(Modifier.size(32.dp))
        MetricStatRow(
            distanceKm = uiState.distanceKm,
            caloriesKcal = uiState.caloriesKcal,
            currentStreak = uiState.currentStreak,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.size(28.dp))
        val remaining = (uiState.dailyGoal - uiState.todaySteps).coerceAtLeast(0)
        val goalSet = uiState.dailyGoal > 0
        val (hint, hintColor) = when {
            goalSet && uiState.todaySteps > uiState.dailyGoal ->
                "Hedefin +${formatInt(uiState.todaySteps - uiState.dailyGoal)} adım üzerindesin" to
                    MaterialTheme.colorScheme.tertiary
            goalSet && uiState.todaySteps >= uiState.dailyGoal ->
                "Bugünkü hedefine ulaştın" to MaterialTheme.colorScheme.primary
            else ->
                "Hedefe ${formatInt(remaining)} adım kaldı" to MaterialTheme.colorScheme.onSurfaceVariant
        }
        Text(
            text = hint,
            style = MaterialTheme.typography.bodyMedium,
            color = hintColor,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.size(16.dp))
    }
}

private fun formatInt(value: Int): String =
    NumberFormat.getIntegerInstance(Locale("tr", "TR")).format(value)

@Composable
private fun StatusPill(uiState: MainUiState, onClick: () -> Unit) {
    val active = uiState.trackingEnabled && uiState.hasActivityPermission &&
        uiState.activeSensorType != ActiveSensorType.NONE
    val label = when {
        !uiState.trackingEnabled || !uiState.hasActivityPermission -> "Duraklatıldı"
        else -> when (uiState.activeSensorType) {
            ActiveSensorType.STEP_COUNTER -> "Donanım sayacı"
            ActiveSensorType.STEP_DETECTOR -> "Adım dedektörü"
            ActiveSensorType.ACCELEROMETER_FALLBACK -> "İvmeölçer modu"
            ActiveSensorType.NONE -> "Sensör bulunamadı"
        }
    }
    val dotColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
