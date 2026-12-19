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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.avenox.adimsayar.domain.DailyStepSummary
import com.avenox.adimsayar.domain.HistoryRange
import java.time.LocalDate
import java.util.Locale

private val dayInitials = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
private val monthShort = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")

private fun parseDate(value: String): LocalDate? =
    try { LocalDate.parse(value.take(10)) } catch (_: Exception) { null }

private fun dayMonthLabel(date: LocalDate?, fallback: String): String =
    date?.let { "${it.dayOfMonth} ${monthShort[it.monthValue - 1]}" } ?: fallback

private fun weekdayLabel(date: LocalDate?): String =
    date?.let { dayInitials[it.dayOfWeek.value - 1] } ?: ""

@Composable
fun HistoryBarChart(
    days: List<DailyStepSummary>,
    dailyGoal: Int,
    selectedRange: HistoryRange,
    modifier: Modifier = Modifier
) {
    // Reset whenever the data set (or range) changes; default to last non-zero day.
    var selectedIndex by remember(Triple(selectedRange, days.firstOrNull()?.date, days.lastOrNull()?.date)) {
        mutableIntStateOf(-1)
    }
    val defaultIndex = remember(days) {
        days.indexOfLast { it.steps > 0 }.takeIf { it >= 0 } ?: days.lastIndex
    }
    val activeIndex = if (selectedIndex in days.indices) selectedIndex else defaultIndex
    val active = days.getOrNull(activeIndex)
    val barPath = remember { Path() }

    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    val highlight = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, color = muted)
    val selectedLabelStyle = TextStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
    val goalLabel = "Bugünkü hedef"

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(44.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (active != null) {
                    val date = parseDate(active.date)
                    Column {
                        Text(
                            text = listOf(weekdayLabel(date), dayMonthLabel(date, active.date))
                                .filter { it.isNotEmpty() }.joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = muted
                        )
                        Text(
                            text = "${formatTurkishInt(active.steps)} adım",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = String.format(Locale("tr", "TR"), "%.2f km", active.distanceKm),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = muted
                    )
                } else {
                    Text("Veri yok", style = MaterialTheme.typography.bodyMedium, color = muted)
                }
            }
            Spacer(Modifier.height(8.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .pointerInput(days) {
                        detectTapGestures { offset ->
                            val n = days.size
                            if (n > 0) {
                                selectedIndex = (offset.x / (size.width / n)).toInt().coerceIn(0, n - 1)
                            }
                        }
                    }
            ) {
                val n = days.size
                if (n == 0) return@Canvas
                val labelArea = 22.dp.toPx()
                val topPad = 14.dp.toPx()
                val chartH = size.height - labelArea - topPad
                val maxSteps = maxOf(dailyGoal, days.maxOf { it.steps }, 1) * 1.08f
                val slot = size.width / n
                val barW = slot * if (n <= 7) 0.5f else 0.62f
                val baseY = topPad + chartH

                for ((i, day) in days.withIndex()) {
                    val cx = slot * i + slot / 2f
                    val isActive = i == activeIndex
                    if (isActive) {
                        drawRoundRect(
                            color = highlight,
                            topLeft = Offset(slot * i + 1.dp.toPx(), 0f),
                            size = androidx.compose.ui.geometry.Size(slot - 2.dp.toPx(), size.height),
                            cornerRadius = CornerRadius(10.dp.toPx())
                        )
                    }
                    val h = (day.steps / maxSteps * chartH).coerceAtLeast(if (day.steps > 0) 2.dp.toPx() else 0f)
                    if (h > 0f) {
                        val overGoal = day.goal > 0 && day.steps > day.goal
                        val reachedGoal = day.goal > 0 && day.steps >= day.goal
                        val color = when {
                            overGoal -> accent
                            reachedGoal -> primary
                            isActive -> primary.copy(alpha = 0.70f)
                            else -> primary.copy(alpha = 0.50f)
                        }
                        val r = minOf(barW / 2f, 6.dp.toPx(), h)
                        val left = cx - barW / 2f
                        val right = cx + barW / 2f
                        barPath.rewind()
                        barPath.addRoundRect(
                            RoundRect(
                                left = left, top = baseY - h, right = right, bottom = baseY,
                                topLeftCornerRadius = CornerRadius(r),
                                topRightCornerRadius = CornerRadius(r),
                                bottomLeftCornerRadius = CornerRadius(1.dp.toPx()),
                                bottomRightCornerRadius = CornerRadius(1.dp.toPx())
                            )
                        )
                        drawPath(barPath, color)
                        if (overGoal) {
                            // Base portion up to the goal in primary; the remainder stays accent.
                            val gh = (day.goal / maxSteps * chartH).coerceAtMost(h)
                            drawRect(
                                color = primary,
                                topLeft = Offset(left, baseY - gh),
                                size = androidx.compose.ui.geometry.Size(barW, gh)
                            )
                        }
                    }
                }

                // baseline
                drawLine(gridColor, Offset(0f, baseY), Offset(size.width, baseY), strokeWidth = 1.dp.toPx())

                // dashed goal line
                if (dailyGoal > 0) {
                    val gy = baseY - dailyGoal / maxSteps * chartH
                    drawLine(
                        color = muted.copy(alpha = 0.55f),
                        start = Offset(0f, gy),
                        end = Offset(size.width, gy),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
                    )
                    val m = textMeasurer.measure(goalLabel, labelStyle)
                    drawText(
                        textLayoutResult = m,
                        topLeft = Offset(
                            size.width - m.size.width - 2.dp.toPx(),
                            (gy - m.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                        )
                    )
                }

                // x labels
                for ((i, day) in days.withIndex()) {
                    val date = parseDate(day.date)
                    val label = if (selectedRange == HistoryRange.WEEK || n <= 7) {
                        weekdayLabel(date)
                    } else if ((n - 1 - i) % 5 == 0) {
                        dayMonthLabel(date, day.date)
                    } else ""
                    if (label.isEmpty()) continue
                    val m = textMeasurer.measure(label, if (i == activeIndex) selectedLabelStyle else labelStyle)
                    val cx = slot * i + slot / 2f
                    val x = (cx - m.size.width / 2f).coerceIn(0f, size.width - m.size.width)
                    drawText(m, topLeft = Offset(x, baseY + 6.dp.toPx()))
                }
            }
        }
    }
}
