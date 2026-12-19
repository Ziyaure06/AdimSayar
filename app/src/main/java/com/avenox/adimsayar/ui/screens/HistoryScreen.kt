package com.avenox.adimsayar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.avenox.adimsayar.domain.HistoryRange
import com.avenox.adimsayar.ui.MainUiState
import com.avenox.adimsayar.ui.components.AppIcons
import com.avenox.adimsayar.ui.components.HistoryBarChart
import com.avenox.adimsayar.ui.components.HourlyStepChart
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val TR = Locale("tr", "TR")

@Composable
fun HistoryScreen(
    uiState: MainUiState,
    onSelectRange: (HistoryRange) -> Unit,
    onShiftDay: (Int) -> Unit,
    onShiftWeek: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val nf = NumberFormat.getIntegerInstance(TR)
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        RangeSwitcher(
            selected = uiState.selectedRange,
            onSelect = onSelectRange,
            modifier = Modifier.fillMaxWidth()
        )

        when (uiState.selectedRange) {
            HistoryRange.DAILY -> {
                Navigator(
                    label = dayLabel(uiState.selectedDayDate, uiState.selectedDayOffset),
                    canGoForward = uiState.selectedDayOffset < 0,
                    onPrevious = { onShiftDay(-1) },
                    onNext = { onShiftDay(1) }
                )
                HourlyStepChart(hours = uiState.hourlySteps, dateKey = uiState.selectedDayDate, modifier = Modifier.fillMaxWidth())
                val total = uiState.hourlySteps.sumOf { it.steps }
                val peak = uiState.hourlySteps.maxByOrNull { it.steps }
                val peakLabel = if (total == 0 || peak == null) {
                    "Veri yok"
                } else {
                    "%02d:00 - %02d:00".format(peak.hour, (peak.hour + 1) % 24)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SummaryCell("Günlük Toplam", nf.format(total))
                    SummaryCell("En Aktif Saat", peakLabel)
                }
            }

            HistoryRange.WEEK -> {
                Navigator(
                    label = weekLabel(uiState.weekStartDate, uiState.weekEndDate, uiState.selectedWeekOffset),
                    canGoForward = uiState.selectedWeekOffset < 0,
                    onPrevious = { onShiftWeek(-1) },
                    onNext = { onShiftWeek(1) }
                )
                HistoryBarChart(
                    days = uiState.historyDays,
                    dailyGoal = uiState.dailyGoal,
                    selectedRange = HistoryRange.WEEK,
                    modifier = Modifier.fillMaxWidth()
                )
                StatsGrid(uiState, nf)
            }

            HistoryRange.MONTH_30 -> {
                HistoryBarChart(
                    days = uiState.historyDays,
                    dailyGoal = uiState.dailyGoal,
                    selectedRange = HistoryRange.MONTH_30,
                    modifier = Modifier.fillMaxWidth()
                )
                StatsGrid(uiState, nf)
            }
        }
        Spacer(Modifier.size(8.dp))
    }
}

@Composable
private fun StatsGrid(uiState: MainUiState, nf: NumberFormat) {
    val stats = uiState.historyStats
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCell("Toplam Adım", nf.format(stats.totalSteps))
            SummaryCell("Günlük Ortalama", nf.format(stats.averageSteps))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCell("En İyi Gün", nf.format(stats.bestDaySteps))
            SummaryCell("Hedefe Ulaşılan", "${stats.goalReachedDays} gün")
        }
    }
}

@Composable
private fun Navigator(
    label: String,
    canGoForward: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(AppIcons.ChevronLeft, contentDescription = "Önceki")
        }
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        IconButton(onClick = onNext, enabled = canGoForward) {
            Icon(AppIcons.ChevronRight, contentDescription = "Sonraki")
        }
    }
}

private fun parseDate(iso: String): LocalDate? = runCatching { LocalDate.parse(iso) }.getOrNull()

private fun shortMonth(date: LocalDate): String = date.month.getDisplayName(TextStyle.SHORT, TR)

private fun dayLabel(iso: String, offset: Int): String {
    val date = parseDate(iso) ?: return ""
    val base = "${date.dayOfMonth} ${shortMonth(date)}"
    return when (offset) {
        0 -> "Bugün · $base"
        -1 -> "Dün · $base"
        else -> "$base, ${date.dayOfWeek.getDisplayName(TextStyle.SHORT, TR)}"
    }
}

private fun weekLabel(startIso: String, endIso: String, offset: Int): String {
    val start = parseDate(startIso) ?: return ""
    val end = parseDate(endIso) ?: return ""
    val range = if (start.month == end.month) {
        "${start.dayOfMonth} - ${end.dayOfMonth} ${shortMonth(end)}"
    } else {
        "${start.dayOfMonth} ${shortMonth(start)} - ${end.dayOfMonth} ${shortMonth(end)}"
    }
    return if (offset == 0) "Bu Hafta · $range" else range
}

@Composable
private fun RangeSwitcher(
    selected: HistoryRange,
    onSelect: (HistoryRange) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(4.dp)
    ) {
        RangeOption("Günlük", selected == HistoryRange.DAILY) { onSelect(HistoryRange.DAILY) }
        RangeOption("Hafta", selected == HistoryRange.WEEK) { onSelect(HistoryRange.WEEK) }
        RangeOption("30 Gün", selected == HistoryRange.MONTH_30) { onSelect(HistoryRange.MONTH_30) }
    }
}

@Composable
private fun RowScope.RangeOption(label: String, isSelected: Boolean, onClick: () -> Unit) {
    val bg = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent
    val fg = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .weight(1f)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg
        )
    }
}

@Composable
private fun RowScope.SummaryCell(label: String, value: String) {
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
