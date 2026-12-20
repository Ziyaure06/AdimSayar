package com.avenox.adimsayar.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.avenox.adimsayar.data.prefs.Gender
import com.avenox.adimsayar.data.prefs.StepSensitivity
import com.avenox.adimsayar.data.prefs.StepSourceMode
import com.avenox.adimsayar.data.prefs.ThemeMode
import com.avenox.adimsayar.sensor.ActiveSensorType
import com.avenox.adimsayar.sensor.SensorCapabilities
import kotlin.math.roundToInt

private const val MIN_GOAL = 1000
private const val MAX_GOAL = 25000
private const val MAX_MANUAL = 50_000
private const val MIN_WEIGHT = 30
private const val MAX_WEIGHT = 200
private const val MIN_HEIGHT = 120
private const val MAX_HEIGHT = 220
private const val MIN_AGE = 10
private const val MAX_AGE = 100
private val goalPresets = listOf(5000, 8000, 10000, 12000)
private val subtractPresets = listOf(1000, 500, 100)
private val addPresets = listOf(100, 500, 1000)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalSettingsSheet(
    currentGoal: Int,
    weightKg: Int,
    heightCm: Int,
    age: Int,
    gender: Gender,
    themeMode: ThemeMode,
    trackingEnabled: Boolean,
    activeSensorType: ActiveSensorType,
    sensitivity: StepSensitivity,
    stepSourceMode: StepSourceMode,
    keepCpuAwakeInAccelMode: Boolean,
    sensorCapabilities: SensorCapabilities,
    onSelectStepSource: (StepSourceMode) -> Unit,
    onToggleKeepCpuAwake: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSaveGoal: (Int) -> Unit,
    onSavePersonalInfo: (weightKg: Int, heightCm: Int, age: Int, gender: Gender) -> Unit,
    onAdjustManualSteps: (Int) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleTracking: (Boolean) -> Unit,
    onSelectSensitivity: (StepSensitivity) -> Unit
) {
    // Each draft is keyed only on its own source value, so an update to one
    // field never resets another field's in-progress drag.
    var goal by remember(currentGoal) { mutableFloatStateOf(currentGoal.coerceIn(MIN_GOAL, MAX_GOAL).toFloat()) }
    var draftWeight by remember(weightKg) { mutableFloatStateOf(weightKg.coerceIn(MIN_WEIGHT, MAX_WEIGHT).toFloat()) }
    var draftHeight by remember(heightCm) { mutableFloatStateOf(heightCm.coerceIn(MIN_HEIGHT, MAX_HEIGHT).toFloat()) }
    var draftAge by remember(age) { mutableFloatStateOf(age.coerceIn(MIN_AGE, MAX_AGE).toFloat()) }
    var draftGender by remember(gender) { mutableStateOf(gender) }
    var personalExpanded by remember { mutableStateOf(false) }
    var manualText by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf<String?>(null) }

    val trimmed = manualText.trim()
    val manualValue: Int? = if (trimmed.isNotEmpty() && trimmed.all { it.isDigit() }) {
        trimmed.toIntOrNull()?.takeIf { it in 1..MAX_MANUAL }
    } else null

    fun adjustSteps(delta: Int) {
        onAdjustManualSteps(delta)
        val abs = formatTurkishInt(kotlin.math.abs(delta))
        confirmation = if (delta >= 0) "+$abs adım eklendi" else "-$abs adım çıkarıldı"
    }

    fun savePersonal(newGender: Gender = draftGender) {
        onSavePersonalInfo(
            draftWeight.roundToInt(),
            draftHeight.roundToInt(),
            draftAge.roundToInt(),
            newGender
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            // 1. Günlük Hedef
            Section("Günlük Hedef", valueText = "${formatTurkishInt(goal.roundToInt())} adım") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    goalPresets.forEach { preset ->
                        FilterChip(
                            selected = goal.roundToInt() == preset,
                            onClick = {
                                goal = preset.toFloat()
                                onSaveGoal(preset)
                            },
                            label = { Text(formatTurkishInt(preset)) }
                        )
                    }
                }
                Slider(
                    value = goal,
                    onValueChange = { goal = it },
                    onValueChangeFinished = { onSaveGoal(goal.roundToInt()) },
                    valueRange = MIN_GOAL.toFloat()..MAX_GOAL.toFloat(),
                    steps = (MAX_GOAL - MIN_GOAL) / 500 - 1
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            // 2. Adım Ekle / Çıkar
            Section("Adım Ekle / Çıkar") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    subtractPresets.forEach { delta ->
                        QuickPill(
                            text = "-${formatTurkishInt(delta)}",
                            tinted = false,
                            onClick = { adjustSteps(-delta) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    addPresets.forEach { delta ->
                        QuickPill(
                            text = "+${formatTurkishInt(delta)}",
                            tinted = true,
                            onClick = { adjustSteps(delta) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualText,
                        onValueChange = { input -> manualText = input },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Özel adım") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = manualText.isNotEmpty() && manualValue == null
                    )
                    OutlinedButton(
                        onClick = {
                            manualValue?.let {
                                adjustSteps(-it)
                                manualText = ""
                            }
                        },
                        enabled = manualValue != null,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)
                    ) { Text("Çıkar") }
                    Button(
                        onClick = {
                            manualValue?.let {
                                adjustSteps(it)
                                manualText = ""
                            }
                        },
                        enabled = manualValue != null,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)
                    ) { Text("Ekle") }
                }
                confirmation?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            // 3. Tema
            Section("Tema") {
                val options = listOf(
                    ThemeMode.SYSTEM to "Sistem",
                    ThemeMode.LIGHT to "Açık",
                    ThemeMode.DARK to "Koyu"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    options.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, options.size)
                        ) { Text(label) }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            // 4. Kişisel Bilgiler (accordion)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val genderText = if (draftGender == Gender.FEMALE) "Kadın" else "Erkek"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { personalExpanded = !personalExpanded }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Kişisel Bilgiler",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "$genderText · ${draftAge.roundToInt()} yaş · " +
                                "${draftHeight.roundToInt()} cm · ${draftWeight.roundToInt()} kg",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (personalExpanded) AppIcons.ChevronUp else AppIcons.ChevronDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(visible = personalExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Cinsiyet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val genders = listOf(Gender.FEMALE to "Kadın", Gender.MALE to "Erkek")
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            genders.forEachIndexed { index, (g, label) ->
                                SegmentedButton(
                                    selected = draftGender == g,
                                    onClick = {
                                        draftGender = g
                                        savePersonal(g)
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(index, genders.size)
                                ) { Text(label) }
                            }
                        }
                        LabeledSlider(
                            label = "Yaş",
                            valueText = "${draftAge.roundToInt()} yaş",
                            value = draftAge,
                            range = MIN_AGE.toFloat()..MAX_AGE.toFloat(),
                            steps = MAX_AGE - MIN_AGE - 1,
                            onChange = { draftAge = it },
                            onFinished = { savePersonal() }
                        )
                        LabeledSlider(
                            label = "Boy",
                            valueText = "${draftHeight.roundToInt()} cm",
                            value = draftHeight,
                            range = MIN_HEIGHT.toFloat()..MAX_HEIGHT.toFloat(),
                            steps = MAX_HEIGHT - MIN_HEIGHT - 1,
                            onChange = { draftHeight = it },
                            onFinished = { savePersonal() }
                        )
                        LabeledSlider(
                            label = "Kilo",
                            valueText = "${draftWeight.roundToInt()} kg",
                            value = draftWeight,
                            range = MIN_WEIGHT.toFloat()..MAX_WEIGHT.toFloat(),
                            steps = MAX_WEIGHT - MIN_WEIGHT - 1,
                            onChange = { draftWeight = it },
                            onFinished = { savePersonal() }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            // 5. Arka Plan Takibi
            Section("Arka Plan Takibi") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Arka planda adım say",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Aktif sensör: " + when (activeSensorType) {
                                ActiveSensorType.STEP_COUNTER -> "Donanım sayacı"
                                ActiveSensorType.STEP_DETECTOR -> "Adım dedektörü"
                                ActiveSensorType.ACCELEROMETER_FALLBACK -> "İvmeölçer"
                                ActiveSensorType.NONE -> "Sensör yok"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = trackingEnabled, onCheckedChange = onToggleTracking)
                }
                Text(
                    "Sensör Kaynağı",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val sources = listOf(
                    StepSourceMode.AUTO to "Otomatik",
                    StepSourceMode.HARDWARE_ONLY to "Donanım",
                    StepSourceMode.ACCELEROMETER to "İvmeölçer"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    sources.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = stepSourceMode == mode,
                            onClick = { onSelectStepSource(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, sources.size)
                        ) { Text(label) }
                    }
                }
                fun mark(present: Boolean) = if (present) "✓" else "—"
                Text(
                    "Cihaz sensörleri: Sayaç ${mark(sensorCapabilities.hasStepCounter)} · " +
                        "Dedektör ${mark(sensorCapabilities.hasStepDetector)} · " +
                        "Jiroskop ${mark(sensorCapabilities.hasGyroscope)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activeSensorType == ActiveSensorType.ACCELEROMETER_FALLBACK ||
                    stepSourceMode == StepSourceMode.ACCELEROMETER
                ) {
                    Text(
                        "Hassasiyet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val levels = listOf(
                        StepSensitivity.LOW to "Düşük",
                        StepSensitivity.MEDIUM to "Orta",
                        StepSensitivity.HIGH to "Yüksek"
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        levels.forEachIndexed { index, (level, label) ->
                            SegmentedButton(
                                selected = sensitivity == level,
                                onClick = { onSelectSensitivity(level) },
                                shape = SegmentedButtonDefaults.itemShape(index, levels.size)
                            ) { Text(label) }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Ekran kapalıyken say",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "İvmeölçer modunda işlemciyi açık tutar (daha fazla pil tüketir)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = keepCpuAwakeInAccelMode,
                            onCheckedChange = onToggleKeepCpuAwake
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPill(text: String, tinted: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (tinted) scheme.primary.copy(alpha = 0.10f) else scheme.surface,
        contentColor = if (tinted) scheme.primary else scheme.onSurfaceVariant,
        border = BorderStroke(
            1.dp,
            if (tinted) scheme.primary.copy(alpha = 0.35f) else scheme.outline.copy(alpha = 0.5f)
        )
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun Section(
    title: String,
    valueText: String? = null,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (valueText != null) {
                Text(
                    valueText,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        content()
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                valueText,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onFinished,
            valueRange = range,
            steps = steps
        )
    }
}
