package com.avenox.adimsayar.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.avenox.adimsayar.sensor.ActiveSensorType

@Composable
fun PermissionBanner(
    hasActivityPermission: Boolean,
    activeSensorType: ActiveSensorType,
    trackingEnabled: Boolean,
    onRequestPermission: () -> Unit,
    onEnableTracking: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (hasActivityPermission && trackingEnabled && activeSensorType != ActiveSensorType.NONE) return

    when {
        !hasActivityPermission -> BannerCard(
            icon = AppIcons.Walk,
            message = "Adım sayımı için fiziksel aktivite izni gerekiyor",
            actionLabel = "İzin Ver",
            onAction = onRequestPermission,
            modifier = modifier
        )
        activeSensorType == ActiveSensorType.NONE -> BannerCard(
            icon = AppIcons.Walk,
            message = "Bu cihazda adım sensörü bulunamadı",
            actionLabel = null,
            onAction = {},
            modifier = modifier
        )
        else -> BannerCard(
            icon = AppIcons.Bolt,
            message = "Arka plan adım sayımı duraklatıldı",
            actionLabel = "Devam Et",
            onAction = onEnableTracking,
            modifier = modifier
        )
    }
}

@Composable
private fun BannerCard(
    icon: ImageVector,
    message: String,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = message,
                modifier = Modifier.weight(1f).padding(vertical = if (actionLabel == null) 6.dp else 0.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (actionLabel != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
