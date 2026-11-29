package com.example.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DiabetesSlotCatalog
import com.example.data.FamilyMemberBadge
import com.example.data.GlucoseContextCatalog
import com.example.data.InsulinSiteCatalog
import com.example.data.InsulinTypeCatalog
import kotlinx.coroutines.delay

@Composable
internal fun WidgetMemberChipRow(
    members: List<FamilyMemberBadge>,
    selectedMember: FamilyMemberBadge,
    onSelect: (FamilyMemberBadge) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        members.forEach { member ->
            val isSel = selectedMember.displayName.equals(member.displayName, ignoreCase = true)
            val memColor = if (member.colorHex != 0L) {
                Color(member.colorHex.toInt())
            } else {
                MaterialTheme.colorScheme.primary
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isSel) {
                    memColor.copy(alpha = 0.22f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelect(member) }
                    .testTag("widget_member_chip_${member.displayName.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(memColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = member.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSel) memColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickGlucoseFloatingCard(
    initialSlot: String,
    familyMembers: List<FamilyMemberBadge>,
    defaultMember: FamilyMemberBadge,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSaveGlucose: (
        mgDl: Int,
        slot: String,
        contextTag: String,
        notes: String,
        memberId: String,
        memberName: String,
        start1hTimer: Boolean
    ) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var mgDlText by remember { mutableStateOf("") }
    var selectedSlot by remember { mutableStateOf(initialSlot) }
    var selectedContextTag by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var start1hTimerSwitch by remember(selectedSlot) {
        mutableStateOf(DiabetesSlotCatalog.canTrigger1hTimerFromSlot(selectedSlot))
    }
    var selectedMember by remember { mutableStateOf(defaultMember) }

    LaunchedEffect(Unit) {
        delay(120L)
        runCatching {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .clickable(enabled = false) {},
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "🩸 Registro Rápido de Glicemia",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            WidgetMemberChipRow(
                members = familyMembers,
                selectedMember = selectedMember,
                onSelect = { selectedMember = it }
            )

            OutlinedTextField(
                value = mgDlText,
                onValueChange = { mgDlText = it.filter { ch -> ch.isDigit() }.take(3) },
                label = { Text("Valor da Glicemia (mg/dL)") },
                placeholder = { Text("Ex: 98") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        val parsed = mgDlText.toIntOrNull() ?: 0
                        if (!isSaving && parsed in 20..600) {
                            onSaveGlucose(
                                parsed,
                                selectedSlot,
                                selectedContextTag,
                                notesText.trim(),
                                selectedMember.userId,
                                selectedMember.displayName,
                                DiabetesSlotCatalog.canTrigger1hTimerFromSlot(selectedSlot) && start1hTimerSwitch
                            )
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("widget_glucose_input")
            )

            Text(
                text = "Período Oficial (1 de 6):",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DiabetesSlotCatalog.allSlots.forEach { slot ->
                    FilterChip(
                        selected = selectedSlot == slot,
                        onClick = { selectedSlot = slot },
                        label = { Text(text = slot, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("widget_glucose_slot_${slot.lowercase().replace(" ", "_")}")
                    )
                }
            }

            if (DiabetesSlotCatalog.canTrigger1hTimerFromSlot(selectedSlot)) {
                val targetPostSlot = DiabetesSlotCatalog.postMealSlotForPreMeal(selectedSlot)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⏱️ Iniciar alarme de 1h ($targetPostSlot) ao salvar",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = start1hTimerSwitch,
                        onCheckedChange = { start1hTimerSwitch = it },
                        modifier = Modifier.testTag("widget_glucose_timer_switch")
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GlucoseContextCatalog.quickContexts.forEach { ctx ->
                    val isSel = selectedContextTag == ctx
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedContextTag = if (isSel) "" else ctx },
                        label = { Text(ctx, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it },
                label = { Text("Observação rápida (opcional)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("widget_glucose_notes_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("widget_glucose_cancel_button")
                ) {
                    Text("Cancelar")
                }
                Spacer(modifier = Modifier.width(8.dp))
                val parsedVal = mgDlText.toIntOrNull() ?: 0
                Button(
                    onClick = {
                        if (parsedVal in 20..600) {
                            onSaveGlucose(
                                parsedVal,
                                selectedSlot,
                                selectedContextTag,
                                notesText.trim(),
                                selectedMember.userId,
                                selectedMember.displayName,
                                DiabetesSlotCatalog.canTrigger1hTimerFromSlot(selectedSlot) && start1hTimerSwitch
                            )
                        }
                    },
                    enabled = !isSaving && parsedVal in 20..600,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("widget_glucose_save_button")
                ) {
                    Text(
                        if (isSaving) "Salvando..." else "Salvar Medição",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickInsulinFloatingCard(
    familyMembers: List<FamilyMemberBadge>,
    defaultMember: FamilyMemberBadge,
    suggestedSite: String,
    lastInsulinType: String?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSaveInsulin: (
        insulinType: String,
        doseUnits: Int,
        site: String,
        notes: String,
        memberId: String,
        memberName: String
    ) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var selectedMember by remember { mutableStateOf(defaultMember) }
    var selectedType by remember {
        mutableStateOf(
            lastInsulinType?.takeIf { it.isNotBlank() } ?: InsulinTypeCatalog.NPH
        )
    }
    var doseText by remember { mutableStateOf("") }
    var selectedSite by remember {
        mutableStateOf(InsulinSiteCatalog.normalizeSite(suggestedSite))
    }
    var notesText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        delay(120L)
        runCatching {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .clickable(enabled = false) {},
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "💉 Registro Rápido de Insulina",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            WidgetMemberChipRow(
                members = familyMembers,
                selectedMember = selectedMember,
                onSelect = { selectedMember = it }
            )

            OutlinedTextField(
                value = doseText,
                onValueChange = { doseText = it.filter { ch -> ch.isDigit() }.take(3) },
                label = { Text("Dose aplicada (UI)") },
                placeholder = { Text("Ex: 12") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        val parsedDose = doseText.toIntOrNull() ?: 0
                        if (!isSaving && parsedDose in 1..200) {
                            onSaveInsulin(
                                selectedType,
                                parsedDose,
                                selectedSite,
                                notesText.trim(),
                                selectedMember.userId,
                                selectedMember.displayName
                            )
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("widget_insulin_dose_input")
            )

            Text(
                text = "Tipo de Insulina:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                InsulinTypeCatalog.presetTypes.forEach { preset ->
                    FilterChip(
                        selected = selectedType.equals(preset, ignoreCase = true),
                        onClick = { selectedType = preset },
                        label = {
                            Text(
                                text = preset.substringBefore(" ("),
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("widget_insulin_type_${preset.substringBefore(" ").lowercase()}")
                    )
                }
            }

            Text(
                text = "Local de Aplicação (rodízio sugerido: $suggestedSite):",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                InsulinSiteCatalog.allSites.forEach { site ->
                    FilterChip(
                        selected = selectedSite == site,
                        onClick = { selectedSite = site },
                        label = { Text(site, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("widget_insulin_site_${site.lowercase().replace(" ", "_")}")
                    )
                }
            }

            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it },
                label = { Text("Observação rápida (opcional)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("widget_insulin_notes_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("widget_insulin_cancel_button")
                ) {
                    Text("Cancelar")
                }
                Spacer(modifier = Modifier.width(8.dp))
                val parsedDose = doseText.toIntOrNull() ?: 0
                Button(
                    onClick = {
                        if (parsedDose in 1..200) {
                            onSaveInsulin(
                                selectedType,
                                parsedDose,
                                selectedSite,
                                notesText.trim(),
                                selectedMember.userId,
                                selectedMember.displayName
                            )
                        }
                    },
                    enabled = !isSaving && parsedDose in 1..200,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("widget_insulin_save_button")
                ) {
                    Text(
                        if (isSaving) "Salvando..." else "Salvar Insulina",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
