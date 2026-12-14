package com.example.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BloodPressureRecord
import com.example.data.DateCalendarUtils
import com.example.data.DiabetesSlotCatalog
import com.example.data.FamilyMemberBadge
import com.example.data.GlucoseContextCatalog
import com.example.data.GlucoseRecord
import com.example.data.HealthModuleState
import com.example.data.InsulinRecord
import com.example.data.InsulinSiteCatalog
import com.example.data.InsulinTypeCatalog
import com.example.data.PregnancyCalculator
import com.example.data.PrivacyScope
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.SavingsGold
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditDppAndUltrasoundDialog(
    initialDppDate: String,
    initialPregnancyEnabled: Boolean = true,
    initialBabyName: String = "",
    initialBabyGender: String = "SURPRESA",
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, dppDateBr: String, babyName: String, babyGender: String) -> Unit
) {
    var dppInput by remember { mutableStateOf(initialDppDate.ifBlank { "15/03/2027" }) }
    var babyNameInput by remember { mutableStateOf(initialBabyName) }
    var babyGenderInput by remember {
        mutableStateOf(
            when (initialBabyGender.trim().uppercase(Locale.ROOT)) {
                "MENINO", "MENINA", "SURPRESA" -> initialBabyGender.trim().uppercase(Locale.ROOT)
                else -> "SURPRESA"
            }
        )
    }
    var useUltrasoundCalculator by remember { mutableStateOf(false) }
    var examDateInput by remember {
        mutableStateOf(OmniDateMaskUtils.epochDayToBrDate(DateCalendarUtils.todayEpochDay()))
    }
    var weeksAtExamText by remember { mutableStateOf("12") }
    var daysAtExamText by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "🤰 Configurar DPP, Ultrassom & Bebê",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = babyNameInput,
                    onValueChange = { babyNameInput = it },
                    label = { Text("Nome do Bebê (opcional)") },
                    placeholder = { Text("Ex.: Aurora, Gael...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_dpp_baby_name_input")
                )

                Text(
                    text = "Sexo do Bebê (concordância nos textos):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "MENINO" to "👦 Menino",
                        "MENINA" to "👧 Menina",
                        "SURPRESA" to "✨ Surpresa"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = babyGenderInput == key,
                            onClick = { babyGenderInput = key },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = if (babyGenderInput == key) FontWeight.ExtraBold else FontWeight.Medium
                                )
                            }
                        )
                    }
                }

                HorizontalDivider()

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useUltrasoundCalculator,
                        onClick = { useUltrasoundCalculator = false },
                        label = { Text("Informar DPP Direta", fontWeight = FontWeight.Bold) }
                    )
                    FilterChip(
                        selected = useUltrasoundCalculator,
                        onClick = { useUltrasoundCalculator = true },
                        label = { Text("Calcular por Ultrassom", fontWeight = FontWeight.Bold) }
                    )
                }

                if (!useUltrasoundCalculator) {
                    MaskedDateTextField(
                        dateValue = dppInput,
                        onDateValueChange = { formatted, _ -> dppInput = formatted },
                        label = "Data Prevista do Parto - DPP (DD/MM/AAAA)",
                        placeholder = "Ex: 15/03/2027",
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "edit_dpp_masked_input"
                    )
                } else {
                    Text(
                        text = "Informe a data em que o ultrassom foi feito e com quantas semanas/dias o bebê estava:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MaskedDateTextField(
                        dateValue = examDateInput,
                        onDateValueChange = { formatted, _ -> examDateInput = formatted },
                        label = "Data do Ultrassom (DD/MM/AAAA)",
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "ultrasound_date_input"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = weeksAtExamText,
                            onValueChange = { weeksAtExamText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Semanas no exame") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = daysAtExamText,
                            onValueChange = { daysAtExamText = it.filter { c -> c.isDigit() }.take(1) },
                            label = { Text("Dias (0 a 6)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val calculatedDpp = remember(examDateInput, weeksAtExamText, daysAtExamText) {
                        PregnancyCalculator.calculateDppFromUltrasound(
                            examDateBr = examDateInput,
                            weeksAtExam = weeksAtExamText.toIntOrNull() ?: 0,
                            daysAtExam = daysAtExamText.toIntOrNull() ?: 0
                        )
                    }
                    if (calculatedDpp != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = IncomeEmerald.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "✓ DPP calculada pelo ultrassom: $calculatedDpp",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = IncomeEmerald,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolvedDpp = if (useUltrasoundCalculator) {
                        PregnancyCalculator.calculateDppFromUltrasound(
                            examDateBr = examDateInput,
                            weeksAtExam = weeksAtExamText.toIntOrNull() ?: 0,
                            daysAtExam = daysAtExamText.toIntOrNull() ?: 0
                        ) ?: dppInput.trim()
                    } else {
                        dppInput.trim()
                    }
                    onSave(initialPregnancyEnabled, resolvedDpp, babyNameInput.trim(), babyGenderInput)
                }
            ) {
                Text("Salvar DPP")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddGlucoseRecordDialog(
    initialRecord: GlucoseRecord? = null,
    initialEpochDay: Long,
    initialSlot: String,
    availableSlots: List<String> = DiabetesSlotCatalog.allSlots,
    defaultScope: String = PrivacyScope.FAMILY,
    memberName: String = "",
    onDismiss: () -> Unit,
    onSave: (
        dateEpochDay: Long,
        timeHHmm: String,
        slot: String,
        valueMgDl: Int,
        notes: String,
        privacyScope: String,
        startOneHourAlarm: Boolean
    ) -> Unit
) {
    var dateDigitsOrFormatted by remember(initialRecord, initialEpochDay) {
        mutableStateOf(OmniDateMaskUtils.epochDayToBrDate(initialRecord?.dateEpochDay ?: initialEpochDay))
    }
    var selectedEpochDay by remember(initialRecord, initialEpochDay) {
        mutableLongStateOf(initialRecord?.dateEpochDay ?: initialEpochDay)
    }
    var valueText by remember(initialRecord) { mutableStateOf(initialRecord?.valueMgDl?.toString() ?: "") }
    var timeText by remember(initialRecord) { mutableStateOf(initialRecord?.timeHHmm ?: DateCalendarUtils.currentTimeHHmm()) }
    var selectedSlot by remember(initialRecord, initialSlot) {
        mutableStateOf(DiabetesSlotCatalog.normalizeSlot(initialRecord?.slot ?: initialSlot))
    }
    var notes by remember(initialRecord) { mutableStateOf(initialRecord?.notes ?: "") }
    var privacyScope by remember(initialRecord, defaultScope) { mutableStateOf(initialRecord?.privacyScope ?: defaultScope) }

    val postMealTargetSlot = remember(selectedSlot) {
        DiabetesSlotCatalog.postMealSlotAfterPreMeal(selectedSlot)
    }
    var startOneHourAlarm by remember(selectedSlot) {
        mutableStateOf(postMealTargetSlot != null && initialRecord == null)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (initialRecord != null) "🩸 Editar Medição de Glicemia" else "🩸 Registrar Medição de Glicemia",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                if (memberName.isNotBlank()) {
                    Text(
                        text = "Paciente: $memberName",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MaskedDateTextField(
                    dateValue = dateDigitsOrFormatted,
                    onDateValueChange = { formatted, parsedEpoch ->
                        dateDigitsOrFormatted = formatted
                        if (parsedEpoch != null) selectedEpochDay = parsedEpoch
                    },
                    label = "Data da Medição (DD/MM/AAAA)",
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "glucose_date_masked_input"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Glicemia (mg/dL)") },
                        placeholder = { Text("Ex: 96") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("glucose_value_input")
                    )
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = { timeText = it },
                        label = { Text("Hora (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Período Oficial (6 Períodos):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DiabetesSlotCatalog.allSlots.forEach { slot ->
                        FilterChip(
                            selected = selectedSlot == slot,
                            onClick = { selectedSlot = slot },
                            label = { Text(slot, fontWeight = if (selectedSlot == slot) FontWeight.ExtraBold else FontWeight.Medium) }
                        )
                    }
                }

                // Switch opcional "Iniciar alarme de 1h ao salvar" ao selecionar "Almoço" ou "Janta"
                if (postMealTargetSlot != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "⏱️ Iniciar alarme de 1h ao salvar",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Dispara o cronômetro de 60 min para medir '$postMealTargetSlot'",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = startOneHourAlarm,
                                onCheckedChange = { startOneHourAlarm = it },
                                modifier = Modifier.testTag("start_1h_alarm_on_save_switch")
                            )
                        }
                    }
                }

                // Chips rápidos de contexto clínico
                Text(
                    text = "Contexto Rápido (toque para adicionar):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlucoseContextCatalog.quickTags.forEach { tag ->
                        val isTagPresent = notes.contains(tag, ignoreCase = true)
                        FilterChip(
                            selected = isTagPresent,
                            onClick = {
                                notes = if (isTagPresent) {
                                    notes.replace(tag, "", ignoreCase = true)
                                        .replace(" •  • ", " • ")
                                        .trim(' ', '•', ',')
                                } else if (notes.isBlank()) {
                                    tag
                                } else {
                                    "${notes.trim()} • $tag"
                                }
                            },
                            label = {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isTagPresent) FontWeight.ExtraBold else FontWeight.Medium
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações / Contexto (refeição, sintomas)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("glucose_notes_input")
                )
            }
        },
        confirmButton = {
            val parsedVal = valueText.toIntOrNull() ?: 0
            Button(
                onClick = {
                    if (parsedVal > 0) {
                        val finalEpoch = OmniDateMaskUtils.parseBrDateToEpochDay(dateDigitsOrFormatted) ?: selectedEpochDay
                        onSave(
                            finalEpoch,
                            timeText,
                            selectedSlot,
                            parsedVal,
                            notes,
                            privacyScope,
                            startOneHourAlarm && postMealTargetSlot != null
                        )
                    }
                },
                enabled = parsedVal > 0,
                modifier = Modifier.testTag("confirm_save_glucose_btn")
            ) {
                Text(if (initialRecord != null) "Atualizar Glicemia" else "Salvar Glicemia")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

// =============================================================================
// MODAL 1-TOQUE DE REGISTRO DE INSULINA E RODÍZIO INTELIGENTE DE LOCAL
// Reutilizado tanto na aba "Saúde & Glicemia" quanto no card expansível do "Hub"
// =============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddInsulinRecordDialog(
    initialRecord: InsulinRecord? = null,
    initialEpochDay: Long = DateCalendarUtils.todayEpochDay(),
    activeMember: FamilyMemberBadge,
    familyMembers: List<FamilyMemberBadge>,
    healthState: HealthModuleState,
    onOpenSchedulesConfig: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (
        dateEpochDay: Long,
        timeHHmm: String,
        insulinType: String,
        units: Int,
        injectionSite: String,
        memberBadge: FamilyMemberBadge,
        notes: String
    ) -> Unit
) {
    var selectedMember by remember(activeMember) { mutableStateOf(activeMember) }
    val latestForMember = remember(healthState.insulinRecords, selectedMember) {
        healthState.latestInsulinForMember(selectedMember.userId, selectedMember.displayName)
    }
    val lastSiteUsed = latestForMember?.injectionSite
    val suggestedNextSite = remember(lastSiteUsed) {
        InsulinSiteCatalog.suggestNextSite(lastSiteUsed)
    }
    val siteHistoryMap = remember(healthState.insulinRecords, selectedMember) {
        healthState.lastApplicationBySiteForMember(selectedMember.userId, selectedMember.displayName)
    }

    val configuredTypes = remember(healthState.insulinConfigs) {
        (healthState.insulinConfigs.map { it.insulinType } + InsulinTypeCatalog.presets)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    val initialType = initialRecord?.insulinType
        ?: healthState.insulinConfigs.firstOrNull()?.insulinType
        ?: latestForMember?.insulinType
        ?: InsulinTypeCatalog.presets.first()

    val defaultDoseForType = remember(initialType, healthState.insulinConfigs) {
        healthState.insulinConfigs.firstOrNull { it.insulinType.equals(initialType, ignoreCase = true) }?.defaultUnits
            ?: latestForMember?.units
            ?: 10
    }

    var selectedType by remember(initialRecord, initialType) { mutableStateOf(initialType) }
    var unitsText by remember(initialRecord, defaultDoseForType) {
        mutableStateOf((initialRecord?.units ?: defaultDoseForType).toString())
    }
    var selectedSite by remember(initialRecord, suggestedNextSite) {
        mutableStateOf(initialRecord?.injectionSite?.ifBlank { suggestedNextSite } ?: suggestedNextSite)
    }
    var dateDigitsOrFormatted by remember(initialRecord, initialEpochDay) {
        val epoch = initialRecord?.dateIso?.let {
            runCatching { java.time.LocalDate.parse(it).toEpochDay() }.getOrNull()
        } ?: initialEpochDay
        mutableStateOf(OmniDateMaskUtils.epochDayToBrDate(epoch))
    }
    var selectedEpochDay by remember(initialRecord, initialEpochDay) {
        val epoch = initialRecord?.dateIso?.let {
            runCatching { java.time.LocalDate.parse(it).toEpochDay() }.getOrNull()
        } ?: initialEpochDay
        mutableLongStateOf(epoch)
    }
    var timeText by remember(initialRecord) {
        mutableStateOf(initialRecord?.timeFormatted?.ifBlank { DateCalendarUtils.currentTimeHHmm() } ?: DateCalendarUtils.currentTimeHHmm())
    }
    var notes by remember(initialRecord) { mutableStateOf(initialRecord?.notes ?: "") }

    val todayIso = remember { DateCalendarUtils.todayIsoDate() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (initialRecord != null) "💉 Editar Aplicação de Insulina" else "💉 Registrar Insulina & Rodízio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Paciente: ${selectedMember.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (onOpenSchedulesConfig != null) {
                    TextButton(onClick = onOpenSchedulesConfig) {
                        Icon(imageVector = Icons.Default.Alarm, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Alarmes", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (familyMembers.size > 1) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        familyMembers.forEach { member ->
                            val isSelected = selectedMember.userId == member.userId ||
                                selectedMember.displayName.equals(member.displayName, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedMember = member },
                                label = {
                                    Text(
                                        text = "${member.avatarEmoji} ${member.displayName}",
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                }

                Text("Tipo de Insulina:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    configuredTypes.forEach { type ->
                        val isSel = selectedType == type
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                selectedType = type
                                val cfgUnits = healthState.insulinConfigs
                                    .firstOrNull { it.insulinType.equals(type, ignoreCase = true) }
                                    ?.defaultUnits
                                if (cfgUnits != null && initialRecord == null) {
                                    unitsText = cfgUnits.toString()
                                }
                            },
                            label = {
                                Text(
                                    text = type,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium
                                )
                            }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = unitsText,
                        onValueChange = { unitsText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Dose (UI)") },
                        placeholder = { Text("Ex: 12") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("insulin_units_input")
                    )
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = { timeText = it },
                        label = { Text("Hora (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                MaskedDateTextField(
                    dateValue = dateDigitsOrFormatted,
                    onDateValueChange = { formatted, parsedEpoch ->
                        dateDigitsOrFormatted = formatted
                        if (parsedEpoch != null) selectedEpochDay = parsedEpoch
                    },
                    label = "Data da Aplicação (DD/MM/AAAA)",
                    modifier = Modifier.fillMaxWidth()
                )

                // Destaque do último local utilizado e sugestão automática do próximo local no rodízio
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = IncomeEmerald.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, IncomeEmerald.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "🔄 Rodízio de Local Sugerido: $suggestedNextSite",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = IncomeEmerald
                        )
                        Text(
                            text = if (!lastSiteUsed.isNullOrBlank()) {
                                "Último local utilizado: $lastSiteUsed (${latestForMember?.timeFormatted.orEmpty()})"
                            } else {
                                "Primeira aplicação registrada • Recomendado iniciar por $suggestedNextSite"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = "Local de Aplicação (com histórico visual por local):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InsulinSiteCatalog.allSites.forEach { site ->
                        val isSelected = selectedSite == site
                        val isLastUsed = site == lastSiteUsed
                        val isSuggested = site == suggestedNextSite
                        val lastRecAtSite = siteHistoryMap[site]
                        val lastWhenText = when {
                            lastRecAtSite == null -> "Livre"
                            lastRecAtSite.dateIso == todayIso -> "Hoje ${lastRecAtSite.timeFormatted}"
                            else -> lastRecAtSite.dateIso.takeLast(5).replace("-", "/")
                        }

                        val borderCol = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            isSuggested -> IncomeEmerald
                            isLastUsed -> SavingsGold
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        }
                        val bgCol = when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            isSuggested -> IncomeEmerald.copy(alpha = 0.14f)
                            isLastUsed -> SavingsGold.copy(alpha = 0.16f)
                            else -> MaterialTheme.colorScheme.surface
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = bgCol,
                            modifier = Modifier
                                .border(
                                    width = if (isSelected || isSuggested) 1.5.dp else 1.dp,
                                    color = borderCol,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedSite = site }
                                .testTag("insulin_site_chip_$site")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = site,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected || isSuggested) FontWeight.ExtraBold else FontWeight.SemiBold
                                    )
                                    if (isSuggested) {
                                        Text(
                                            text = "• Sugerido",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = IncomeEmerald
                                        )
                                    } else if (isLastUsed) {
                                        Text(
                                            text = "• Último",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFB45309)
                                        )
                                    }
                                }
                                Text(
                                    text = "Última vez: $lastWhenText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações opcionais") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val parsedUnits = unitsText.toIntOrNull() ?: 0
            Button(
                onClick = {
                    if (parsedUnits > 0) {
                        val finalEpoch = OmniDateMaskUtils.parseBrDateToEpochDay(dateDigitsOrFormatted) ?: selectedEpochDay
                        onSave(
                            finalEpoch,
                            timeText,
                            selectedType,
                            parsedUnits,
                            selectedSite,
                            selectedMember,
                            notes
                        )
                    }
                },
                enabled = parsedUnits > 0,
                modifier = Modifier.testTag("confirm_save_insulin_btn")
            ) {
                Text(if (initialRecord != null) "Atualizar Insulina" else "Registrar Insulina")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
internal fun AddBloodPressureRecordDialog(
    initialRecord: BloodPressureRecord? = null,
    initialEpochDay: Long,
    defaultScope: String,
    onDismiss: () -> Unit,
    onSave: (
        dateEpochDay: Long,
        timeHHmm: String,
        systolic: Int,
        diastolic: Int,
        pulseBpm: Int,
        notes: String,
        privacyScope: String
    ) -> Unit
) {
    var dateDigitsOrFormatted by remember(initialRecord, initialEpochDay) {
        mutableStateOf(OmniDateMaskUtils.epochDayToBrDate(initialRecord?.dateEpochDay ?: initialEpochDay))
    }
    var selectedEpochDay by remember(initialRecord, initialEpochDay) {
        mutableLongStateOf(initialRecord?.dateEpochDay ?: initialEpochDay)
    }
    var sysText by remember(initialRecord) { mutableStateOf(initialRecord?.systolic?.toString() ?: "120") }
    var diaText by remember(initialRecord) { mutableStateOf(initialRecord?.diastolic?.toString() ?: "80") }
    var pulseText by remember(initialRecord) { mutableStateOf(initialRecord?.pulseBpm?.toString() ?: "72") }
    var timeText by remember(initialRecord) { mutableStateOf(initialRecord?.timeHHmm ?: DateCalendarUtils.currentTimeHHmm()) }
    var notes by remember(initialRecord) { mutableStateOf(initialRecord?.notes ?: "") }
    var privacyScope by remember(initialRecord, defaultScope) { mutableStateOf(initialRecord?.privacyScope ?: defaultScope) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialRecord != null) "❤️ Editar Pressão Arterial" else "❤️ Registrar Pressão Arterial",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MaskedDateTextField(
                    dateValue = dateDigitsOrFormatted,
                    onDateValueChange = { formatted, parsedEpoch ->
                        dateDigitsOrFormatted = formatted
                        if (parsedEpoch != null) selectedEpochDay = parsedEpoch
                    },
                    label = "Data da Aferição (DD/MM/AAAA)",
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "bp_date_masked_input"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sysText,
                        onValueChange = { sysText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Sistólica (PAS)") },
                        placeholder = { Text("120") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bp_systolic_input")
                    )
                    OutlinedTextField(
                        value = diaText,
                        onValueChange = { diaText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Diastólica (PAD)") },
                        placeholder = { Text("80") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bp_diastolic_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pulseText,
                        onValueChange = { pulseText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Pulso (bpm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = { timeText = it },
                        label = { Text("Hora (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = privacyScope == PrivacyScope.PERSONAL,
                        onClick = { privacyScope = PrivacyScope.PERSONAL },
                        label = { Text("🔒 Individual") }
                    )
                    FilterChip(
                        selected = privacyScope == PrivacyScope.FAMILY,
                        onClick = { privacyScope = PrivacyScope.FAMILY },
                        label = { Text("👨‍👩‍👧‍👦 Familiar") }
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações (em repouso, medicação, sintomas)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bp_notes_input")
                )
            }
        },
        confirmButton = {
            val sys = sysText.toIntOrNull() ?: 0
            val dia = diaText.toIntOrNull() ?: 0
            val pulse = pulseText.toIntOrNull() ?: 72
            Button(
                onClick = {
                    if (sys > 0 && dia > 0) {
                        val finalEpoch = OmniDateMaskUtils.parseBrDateToEpochDay(dateDigitsOrFormatted) ?: selectedEpochDay
                        onSave(finalEpoch, timeText, sys, dia, pulse, notes, privacyScope)
                    }
                },
                enabled = sys > 0 && dia > 0,
                modifier = Modifier.testTag("confirm_save_bp_btn")
            ) {
                Text(if (initialRecord != null) "Atualizar Pressão" else "Salvar Pressão")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
