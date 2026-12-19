package com.avenox.adimsayar.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.avenox.adimsayar.domain.HourlyStepSummary
import java.time.LocalTime

private val axisHours = intArrayOf(0, 6, 12, 18, 23)

private fun hourLabel(h: Int) = "%02d".format(h)

@Composable
fun HourlyStepChart(
    hours: List<HourlyStepSummary>,
    dateKey: String = "",
    modifier: Modifier = Modifier
) {
    val values = remember(hours) {
        IntArray(24).also { arr ->
            hours.forEach { if (it.hour in 0..23) arr[it.hour] += it.steps.coerceAtLeast(0) }
        }
    }
    val peak = remember(values) { values.max() }
    val hasData = peak > 0
    val defaultIndex = remember(values) {
        if (peak > 0) values.indexOfFirst { it == peak } else LocalTime.now().hour
    }
    var selectedIndex by remember(dateKey) { mutableIntStateOf(-1) }
    val active = if (selectedIndex in 0..23) selectedIndex else defaultIndex

    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val tick = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, color = muted)
    val selectedLabelStyle = TextStyle(
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.SemiBold
    )
    val barPath = remember { Path() }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${hourLabel(active)}:00 - ${hourLabel((active + 1) % 24)}:00",
                    style = MaterialTheme.typography.labelLarge,
                    color = muted
                )
                Text(
                    text = "${formatTurkishInt(values[active])} adım",
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(12.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .pointerInput(values) {
                        detectTapGestures { offset ->
                            selectedIndex = (offset.x / (size.width / 24f)).toInt().coerceIn(0, 23)
                        }
                    }
            ) {
                val labelArea = 20.dp.toPx()
                val chartH = size.height - labelArea
                val slot = size.width / 24f
                val barW = slot * 0.6f
                val baseY = chartH
                val minH = 2.dp.toPx()

                for (i in 0 until 24) {
                    val cx = slot * i + slot / 2f
                    if (i == active) {
                        drawRoundRect(
                            color = highlight,
                            topLeft = Offset(slot * i, 0f),
                            size = Size(slot, size.height),
                            cornerRadius = CornerRadius(6.dp.toPx())
                        )
                    }
                    val v = values[i]
                    if (v <= 0) {
                        drawRect(
                            color = tick,
                            topLeft = Offset(cx - barW / 2f, baseY - minH),
                            size = Size(barW, minH)
                        )
                        continue
                    }
                    val h = (v.toFloat() / peak * (chartH - 6.dp.toPx())).coerceAtLeast(minH)
                    val strong = i == active || v >= peak * 0.6f
                    val r = minOf(barW / 2f, 4.dp.toPx(), h)
                    barPath.rewind()
                    barPath.addRoundRect(
                        RoundRect(
                            left = cx - barW / 2f, top = baseY - h,
                            right = cx + barW / 2f, bottom = baseY,
                            topLeftCornerRadius = CornerRadius(r),
                            topRightCornerRadius = CornerRadius(r)
                        )
                    )
                    drawPath(barPath, if (strong) primary else primary.copy(alpha = 0.55f))
                }

                for (h in axisHours) {
                    val m = textMeasurer.measure(
                        hourLabel(h),
                        if (h == active) selectedLabelStyle else labelStyle
                    )
                    val cx = slot * h + slot / 2f
                    val x = (cx - m.size.width / 2f).coerceIn(0f, size.width - m.size.width)
                    drawText(m, topLeft = Offset(x, baseY + 5.dp.toPx()))
                }
            }

            if (!hasData) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Bu gün için saatlik kayıt yok",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }
        }
    }
}
