package com.avenox.adimsayar.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale

private val TurkishLocale = Locale("tr", "TR")

internal fun formatTurkishInt(value: Int): String =
    NumberFormat.getIntegerInstance(TurkishLocale).format(value)

@Composable
fun StepProgressRing(
    steps: Int,
    goal: Int,
    progress: Float,
    overGoalProgress: Float,
    completedLaps: Int,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "ringProgress"
    )
    val animatedOver by animateFloatAsState(
        targetValue = if (goal > 0 && steps > goal) (steps - goal).toFloat() / goal.toFloat() else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "ringOverProgress"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val arcColor = MaterialTheme.colorScheme.primary
    val overColor = MaterialTheme.colorScheme.tertiary
    val percent = if (goal > 0) (steps.coerceAtLeast(0).toLong() * 100L / goal).toInt() else 0

    val density = LocalDensity.current
    val strokePx = remember(density) { with(density) { 16.dp.toPx() } }
    val trackStroke = remember(strokePx) { Stroke(width = strokePx) }
    val roundStroke = remember(strokePx) { Stroke(width = strokePx, cap = StrokeCap.Round) }

    Box(modifier = modifier.size(248.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(248.dp)) {
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = trackStroke
            )
            // Full green ring stays underneath once the goal is exceeded.
            val firstLap = if (animatedOver > 0f) 1f else animated
            if (firstLap > 0f) {
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = 360f * firstLap,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = roundStroke
                )
            }
            if (animatedOver > 0f) {
                val rem = animatedOver % 1f
                val sweep = if (rem == 0f) 360f else 360f * rem
                drawArc(
                    color = overColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = roundStroke
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = formatTurkishInt(steps),
                style = TextStyle(
                    fontSize = 52.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-1).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = "adım",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Text(
                    text = "/ ${formatTurkishInt(goal)} hedef · %$percent",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (goal > 0 && steps > goal) {
                Spacer(Modifier.height(8.dp))
                val extra = formatTurkishInt(steps - goal)
                Text(
                    text = if (completedLaps >= 2) "${completedLaps}. tur · +$extra" else "+$extra ekstra",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            } else if (goal > 0 && steps == goal) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Hedef tamamlandı",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
